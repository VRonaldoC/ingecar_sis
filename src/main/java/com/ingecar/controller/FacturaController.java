package com.ingecar.controller;

import com.ingecar.entity.DetalleServicio;
import com.ingecar.entity.OrdenServicio;
import com.ingecar.entity.Usuario;
import com.ingecar.service.DetalleServicioService;
import com.ingecar.service.FacturaPdfService;
import com.ingecar.service.OrdenService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

@Controller
@RequestMapping("/factura")
public class FacturaController {

    @Autowired
    private OrdenService ordenService;

    @Autowired
    private DetalleServicioService detalleServicioService;

    @Autowired
    private FacturaPdfService facturaPdfService;

    /**
     * Factura PDF de una orden.
     *
     * El administrador puede descargar cualquiera. El cliente solo la orden
     * cuya placa consultó previamente en /consulta (el rol Cliente no puede
     * consultar por otros medios).
     */
    @GetMapping("/pdf/{ordenId}")
    public ResponseEntity<byte[]> descargarFactura(@PathVariable Integer ordenId,
                                                   HttpSession session) {
        Usuario usuario = (Usuario) session.getAttribute("usuario");
        if (usuario == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        OrdenServicio orden = ordenService.obtenerPorId(ordenId);
        if (orden == null) {
            return ResponseEntity.notFound().build();
        }

        if (!usuario.isAdministrador()) {
            if (!usuario.isCliente()) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }

            String placaConsultada = (String) session.getAttribute("consultaPlaca");
            boolean esSuVehiculo = placaConsultada != null
                    && orden.getVehiculo() != null
                    && placaConsultada.equalsIgnoreCase(orden.getVehiculo().getPlaca());

            if (!esSuVehiculo) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
        }

        List<DetalleServicio> detalles = detalleServicioService.listarPorOrden(ordenId);
        byte[] pdf = facturaPdfService.generarFacturaPdf(orden, detalles);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline()
                                .filename("factura-" + ordenId + ".pdf")
                                .build()
                                .toString())
                .body(pdf);
    }
}
