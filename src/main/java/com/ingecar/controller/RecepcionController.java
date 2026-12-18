package com.ingecar.controller;

import com.ingecar.entity.OrdenServicio;
import com.ingecar.entity.Usuario;
import com.ingecar.service.OrdenService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Panel de recepción: clientes, apertura de órdenes y entrega de vehículos.
 */
@Controller
@RequestMapping("/recepcion")
public class RecepcionController {

    @Autowired
    private OrdenService ordenService;

    @GetMapping
    public String index(Model model, HttpSession session) {
        cargarDatosPanel(model, session);
        return "recepcion/index";
    }

    @GetMapping("/entrega")
    public String entrega(Model model, HttpSession session) {
        Usuario usuario = (Usuario) session.getAttribute("usuario");
        List<OrdenServicio> ordenes = ordenService.listarTodas();

        List<OrdenServicio> pendientes = ordenes.stream()
                .filter(o -> o.getEstado() == OrdenServicio.EstadoOrden.completado)
                .sorted(porFechaDesc())
                .toList();

        List<OrdenServicio> entregadas = ordenes.stream()
                .filter(o -> o.getEstado() == OrdenServicio.EstadoOrden.entregado)
                .sorted(porFechaDesc())
                .limit(10)
                .toList();

        model.addAttribute("usuario", usuario);
        model.addAttribute("pendientes", pendientes);
        model.addAttribute("entregadas", entregadas);
        return "recepcion/entrega";
    }

    private void cargarDatosPanel(Model model, HttpSession session) {
        Usuario usuario = (Usuario) session.getAttribute("usuario");
        List<OrdenServicio> ordenes = ordenService.listarTodas();
        LocalDate hoy = LocalDate.now();

        long clientesAtendidosHoy = ordenes.stream()
                .filter(o -> o.getFechaIngreso() != null && o.getFechaIngreso().toLocalDate().equals(hoy))
                .map(o -> o.getCliente() != null ? o.getCliente().getIdCliente() : null)
                .filter(Objects::nonNull)
                .distinct()
                .count();

        long ordenesAbiertas = ordenes.stream()
                .filter(o -> o.getEstado() != OrdenServicio.EstadoOrden.entregado)
                .count();

        long entregasPendientes = ordenes.stream()
                .filter(o -> o.getEstado() == OrdenServicio.EstadoOrden.completado)
                .count();

        List<OrdenServicio> recientes = ordenes.stream()
                .sorted(porFechaDesc())
                .limit(8)
                .toList();

        model.addAttribute("usuario", usuario);
        model.addAttribute("clientesAtendidosHoy", clientesAtendidosHoy);
        model.addAttribute("ordenesAbiertas", ordenesAbiertas);
        model.addAttribute("entregasPendientes", entregasPendientes);
        model.addAttribute("ordenesRecientes", recientes);
    }

    private Comparator<OrdenServicio> porFechaDesc() {
        return (a, b) -> {
            if (a.getFechaIngreso() == null && b.getFechaIngreso() == null) return 0;
            if (a.getFechaIngreso() == null) return 1;
            if (b.getFechaIngreso() == null) return -1;
            return b.getFechaIngreso().compareTo(a.getFechaIngreso());
        };
    }
}
