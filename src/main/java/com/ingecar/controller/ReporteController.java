package com.ingecar.controller;
import com.ingecar.entity.OrdenServicio;
import com.ingecar.service.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
@Controller
@RequestMapping("/reportes")
public class ReporteController {
    @Autowired private OrdenService ordenService;
    @Autowired private ClienteService clienteService;
    private void verificarAutenticacion(HttpSession session) {
        if (session.getAttribute("usuario") == null) throw new RuntimeException("Usuario no autenticado");
    }
    @GetMapping
    public String reportes(Model model, HttpSession session) {
        verificarAutenticacion(session);

        long pendientes = ordenService.contarPorEstado(OrdenServicio.EstadoOrden.pendiente);
        long enProceso = ordenService.contarPorEstado(OrdenServicio.EstadoOrden.en_proceso);
        long completadas = ordenService.contarPorEstado(OrdenServicio.EstadoOrden.completado);
        long entregadas = ordenService.contarPorEstado(OrdenServicio.EstadoOrden.entregado);
        long total = pendientes + enProceso + completadas + entregadas;
        long max = Math.max(Math.max(pendientes, enProceso), Math.max(completadas, entregadas));

        List<OrdenServicio> todas = ordenService.listarTodas();
        double ingresosEntregados = todas.stream()
                .filter(o -> o.getEstado() == OrdenServicio.EstadoOrden.entregado)
                .mapToDouble(o -> o.getCostoTotal() != null ? o.getCostoTotal() : 0)
                .sum();
        double montoEnTaller = todas.stream()
                .filter(o -> o.getEstado() != OrdenServicio.EstadoOrden.entregado)
                .mapToDouble(o -> o.getCostoTotal() != null ? o.getCostoTotal() : 0)
                .sum();

        model.addAttribute("totalClientes", clienteService.contarClientes());
        model.addAttribute("ordenesPendientes", pendientes);
        model.addAttribute("ordenesEnProceso", enProceso);
        model.addAttribute("ordenesCompletadas", completadas);
        model.addAttribute("ordenesEntregadas", entregadas);
        model.addAttribute("totalOrdenes", total);
        model.addAttribute("pctPendientes", porcentaje(pendientes, max));
        model.addAttribute("pctEnProceso", porcentaje(enProceso, max));
        model.addAttribute("pctCompletadas", porcentaje(completadas, max));
        model.addAttribute("pctEntregadas", porcentaje(entregadas, max));
        model.addAttribute("ingresosEntregados", ingresosEntregados);
        model.addAttribute("montoEnTaller", montoEnTaller);
        return "reportes/index";
    }

    private int porcentaje(long valor, long max) {
        return max <= 0 ? 0 : (int) Math.round(valor * 100.0 / max);
    }
    @GetMapping("/servicios")
    public String reporteServicios(
            @RequestParam(required = false) String fechaInicio,
            @RequestParam(required = false) String fechaFin,
            Model model, HttpSession session) {
        verificarAutenticacion(session);
        List<OrdenServicio> todasOrdenes = ordenService.listarTodas();
        List<OrdenServicio> ordenesFiltradas;
        if (fechaInicio != null && !fechaInicio.isEmpty() && 
            fechaFin != null && !fechaFin.isEmpty()) {
            LocalDate inicio = LocalDate.parse(fechaInicio);
            LocalDate fin = LocalDate.parse(fechaFin);
            ordenesFiltradas = todasOrdenes.stream()
                .filter(orden -> {
                    LocalDate fechaOrden = orden.getFechaIngreso().toLocalDate();
                    return (fechaOrden.isEqual(inicio) || fechaOrden.isAfter(inicio)) &&
                           (fechaOrden.isEqual(fin) || fechaOrden.isBefore(fin.plusDays(1)));
                })
                .toList();
            model.addAttribute("fechaInicio", fechaInicio);
            model.addAttribute("fechaFin", fechaFin);
            model.addAttribute("mostrandoFiltrado", true);
        } else {
            ordenesFiltradas = todasOrdenes;
            model.addAttribute("mostrandoFiltrado", false);
        }
        model.addAttribute("ordenes", ordenesFiltradas);
        return "reportes/servicios";
    }
}