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

import java.util.Comparator;
import java.util.List;

/**
 * Panel del técnico: solo sus órdenes asignadas y las acciones de
 * diagnóstico / avance.
 */
@Controller
@RequestMapping("/tecnico")
public class TecnicoController {

    @Autowired
    private OrdenService ordenService;

    @GetMapping
    public String index(Model model, HttpSession session) {
        cargarDatos(model, session);
        return "tecnico/index";
    }

    @GetMapping("/ordenes")
    public String misOrdenes(Model model, HttpSession session) {
        cargarDatos(model, session);
        return "tecnico/ordenes";
    }

    private void cargarDatos(Model model, HttpSession session) {
        Usuario usuario = (Usuario) session.getAttribute("usuario");
        List<OrdenServicio> ordenes;

        if (usuario != null && usuario.isTecnico()) {
            ordenes = ordenService.listarPorTecnico(usuario.getIdUsuario());
        } else {
            // El administrador puede supervisar el panel completo.
            ordenes = ordenService.listarTodas();
        }

        ordenes = ordenes.stream()
                .sorted(Comparator.comparing(OrdenServicio::getIdOrden,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        long asignadas = ordenes.stream()
                .filter(o -> o.getEstado() != OrdenServicio.EstadoOrden.entregado)
                .count();
        long enDiagnostico = ordenes.stream()
                .filter(o -> o.getEstado() == OrdenServicio.EstadoOrden.pendiente)
                .count();
        long enProgreso = ordenes.stream()
                .filter(o -> o.getEstado() == OrdenServicio.EstadoOrden.en_proceso)
                .count();

        model.addAttribute("usuario", usuario);
        model.addAttribute("ordenes", ordenes);
        model.addAttribute("asignadas", asignadas);
        model.addAttribute("enDiagnostico", enDiagnostico);
        model.addAttribute("enProgreso", enProgreso);
        model.addAttribute("esTecnico", usuario != null && usuario.isTecnico());
    }
}
