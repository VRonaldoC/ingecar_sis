package com.ingecar.controller;

import com.ingecar.entity.*;
import com.ingecar.service.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.util.stream.Collectors;

import java.util.List;

@Controller
@RequestMapping("/ordenes")
public class OrderController {
    
    @Autowired private CatalogoServicioService catalogoServicioService;
    @Autowired private VehiculoService vehiculoService;
    @Autowired private UsuarioService usuarioService;
    @Autowired private OrdenService ordenService;
    @Autowired private DetalleServicioService detalleServicioService;
    @Autowired private ClienteService clienteService;
    
    private void verificarAutenticacion(HttpSession session) {
        if (session.getAttribute("usuario") == null) throw new RuntimeException("Usuario no autenticado");
    }

    private Usuario usuarioSesion(HttpSession session) {
        return (Usuario) session.getAttribute("usuario");
    }

    private boolean esAdminORecepcion(Usuario usuario) {
        return usuario != null && (usuario.isAdministrador() || usuario.isRecepcionista());
    }

    private boolean tecnicoAsignado(Usuario usuario, OrdenServicio orden) {
        return usuario != null && usuario.isTecnico()
                && orden.getTecnicoAsignado() != null
                && usuario.getIdUsuario().equals(orden.getTecnicoAsignado().getIdUsuario());
    }

    private boolean puedeVerOrden(Usuario usuario, OrdenServicio orden) {
        return usuario != null && (usuario.isAdministrador() || usuario.isRecepcionista()
                || tecnicoAsignado(usuario, orden));
    }
    
    @GetMapping 
    public String listarOrdenes(Model model, HttpSession session) {
        verificarAutenticacion(session);
        Usuario usuario = usuarioSesion(session);
        if (usuario != null && usuario.isTecnico()) {
            return "redirect:/tecnico";
        }
        model.addAttribute("ordenes", ordenService.listarTodas());
        model.addAttribute("usuario", usuario);
        model.addAttribute("esAdmin", usuario != null && usuario.isAdministrador());
        model.addAttribute("esRecepcion", usuario != null && usuario.isRecepcionista());
        return "ordenes/listar";
    }
    
    @GetMapping("/nueva/{placa}") 
    public String nuevaOrden(@PathVariable String placa, Model model, HttpSession session) {
        verificarAutenticacion(session);
        Vehiculo vehiculo = vehiculoService.obtenerPorPlaca(placa);
        if (vehiculo == null) return "redirect:/clientes";
        if (vehiculo.getCliente() == null) return "redirect:/vehiculos/editar/" + vehiculo.getIdVehiculo() + "?error=SinCliente";
        
        OrdenServicio orden = new OrdenServicio();
        orden.setVehiculo(vehiculo);
        orden.setCliente(vehiculo.getCliente());
        
        Usuario usuarioSesion = (Usuario) session.getAttribute("usuario");
        if (usuarioSesion != null && usuarioSesion.isRecepcionista()) {
            orden.setUsuarioRecepcion(usuarioSesion);
        }
        
        model.addAttribute("orden", orden);
        model.addAttribute("tecnicos", usuarioService.listarTecnicosActivos());
        model.addAttribute("servicios", catalogoServicioService.listarActivos());
        model.addAttribute("recepcionistas", usuarioService.listarRecepcionistasActivos());
        return "ordenes/form";
    }
    
    @PostMapping("/guardar") 
    public String guardarOrden(@ModelAttribute OrdenServicio orden, 
                              @RequestParam(required = false) List<Integer> serviciosSeleccionados,
                              HttpSession session) {
        verificarAutenticacion(session);
        
        if (orden.getTecnicoAsignado() != null && orden.getTecnicoAsignado().getIdUsuario() != null) {
            if (orden.getTecnicoAsignado().getIdUsuario() == 0) {
                orden.setTecnicoAsignado(null);
            } else {
                Usuario tecnico = usuarioService.obtenerPorId(orden.getTecnicoAsignado().getIdUsuario());
                orden.setTecnicoAsignado(tecnico);
            }
        }
        
        if (orden.getUsuarioRecepcion() != null && orden.getUsuarioRecepcion().getIdUsuario() != null) {
            if (orden.getUsuarioRecepcion().getIdUsuario() == 0) {
                orden.setUsuarioRecepcion(null);
            } else {
                Usuario recepcionista = usuarioService.obtenerPorId(orden.getUsuarioRecepcion().getIdUsuario());
                orden.setUsuarioRecepcion(recepcionista);
            }
        }
        
        orden = ordenService.guardar(orden);
        
        if (serviciosSeleccionados != null && !serviciosSeleccionados.isEmpty()) {
            for (Integer idServicio : serviciosSeleccionados) {
                CatalogoServicio servicio = catalogoServicioService.obtenerPorId(idServicio);
                if (servicio != null) {
                    DetalleServicio detalle = new DetalleServicio(orden, servicio, 1);
                    detalleServicioService.guardar(detalle);
                }
            }
            ordenService.actualizarCostoTotal(orden.getIdOrden());
        }
        
        return "redirect:/ordenes/id/" + orden.getIdOrden();
    }
    
    @GetMapping("/detalle/dni/{dni}")
    public String detalleOrdenPorDni(@PathVariable String dni, Model model, HttpSession session) {
        verificarAutenticacion(session);
        
        Cliente cliente = clienteService.obtenerPorDni(dni);
        if (cliente == null) {
            return "redirect:/ordenes?error=No existe cliente con DNI: " + dni;
        }
        
        List<OrdenServicio> ordenesCliente = ordenService.listarPorCliente(cliente.getIdCliente());
        
        if (ordenesCliente.isEmpty()) {
            return "redirect:/ordenes?error=El cliente " + cliente.getNombreCompleto() + " no tiene órdenes";
        }
        
        OrdenServicio orden = ordenesCliente.get(ordenesCliente.size() - 1);

        if (!puedeVerOrden(usuarioSesion(session), orden)) {
            return "redirect:/tecnico?error=OrdenNoAsignada";
        }
        
        model.addAttribute("orden", orden);
        model.addAttribute("detalles", detalleServicioService.listarPorOrden(orden.getIdOrden()));
        model.addAttribute("todasOrdenesCliente", ordenesCliente);
        model.addAttribute("cliente", cliente);

        Usuario usuario = usuarioSesion(session);
        model.addAttribute("usuario", usuario);
        model.addAttribute("esAdmin", usuario != null && usuario.isAdministrador());
        model.addAttribute("esRecepcion", usuario != null && usuario.isRecepcionista());
        model.addAttribute("esTecnico", usuario != null && usuario.isTecnico());
        
        return "ordenes/detalle";
    }
    
    @GetMapping("/detalle/id/{id}")
    public String detalleOrdenPorId(@PathVariable Integer id, Model model, HttpSession session) {
        verificarAutenticacion(session);
        OrdenServicio orden = ordenService.obtenerPorId(id);
        if (orden == null) return "redirect:/ordenes?error=No existe orden #" + id;

        if (!puedeVerOrden(usuarioSesion(session), orden)) {
            return "redirect:/tecnico?error=OrdenNoAsignada";
        }
        
        if (orden.getCliente() != null) {
            List<OrdenServicio> ordenesCliente = ordenService.listarPorCliente(orden.getCliente().getIdCliente());
            model.addAttribute("todasOrdenesCliente", ordenesCliente);
        }
        
        model.addAttribute("orden", orden);
        model.addAttribute("detalles", detalleServicioService.listarPorOrden(id));

        Usuario usuario = usuarioSesion(session);
        model.addAttribute("usuario", usuario);
        model.addAttribute("esAdmin", usuario != null && usuario.isAdministrador());
        model.addAttribute("esRecepcion", usuario != null && usuario.isRecepcionista());
        model.addAttribute("esTecnico", usuario != null && usuario.isTecnico());
        return "ordenes/detalle";
    }
    
    @GetMapping("/id/{id}")
    public String detalleOrdenPorId2(@PathVariable Integer id, Model model, HttpSession session) {
        return detalleOrdenPorId(id, model, session);
    }
    
    @GetMapping("/actualizar-estado/{id}/{estado}") 
    public String actualizarEstado(@PathVariable Integer id,
                                   @PathVariable OrdenServicio.EstadoOrden estado, 
                                   HttpSession session) {
        verificarAutenticacion(session);
        Usuario usuario = usuarioSesion(session);
        if (usuario == null || !usuario.isAdministrador()) {
            return "redirect:/auth/acceso-denegado";
        }
        ordenService.actualizarEstado(id, estado);
        return "redirect:/ordenes/id/" + id;
    }

    /** Recepción entrega el vehículo al cliente. */
    @PostMapping("/entregar/{id}")
    public String entregarVehiculo(@PathVariable Integer id, HttpSession session,
                                   RedirectAttributes redirectAttributes) {
        Usuario usuario = usuarioSesion(session);
        if (!esAdminORecepcion(usuario)) {
            return "redirect:/auth/acceso-denegado";
        }

        OrdenServicio orden = ordenService.obtenerPorId(id);
        if (orden == null) {
            redirectAttributes.addFlashAttribute("error", "La orden #" + id + " no existe");
            return "redirect:/recepcion/entrega";
        }

        ordenService.actualizarEstado(id, OrdenServicio.EstadoOrden.entregado);
        redirectAttributes.addFlashAttribute("success",
                "Vehículo de la orden #" + id + " entregado al cliente");
        return "redirect:/recepcion/entrega";
    }

    /** Formulario de diagnóstico para el técnico asignado (o administrador). */
    @GetMapping("/diagnostico/{id}")
    public String mostrarDiagnostico(@PathVariable Integer id, Model model, HttpSession session,
                                     RedirectAttributes redirectAttributes) {
        Usuario usuario = usuarioSesion(session);
        OrdenServicio orden = ordenService.obtenerPorId(id);

        if (orden == null) {
            redirectAttributes.addFlashAttribute("error", "La orden #" + id + " no existe");
            return "redirect:/tecnico";
        }
        if (!puedeVerOrden(usuario, orden)) {
            redirectAttributes.addFlashAttribute("error", "Esta orden no está asignada a usted");
            return "redirect:/tecnico";
        }

        model.addAttribute("orden", orden);
        model.addAttribute("usuario", usuario);
        model.addAttribute("esAdmin", usuario != null && usuario.isAdministrador());
        model.addAttribute("estados", List.of(
                OrdenServicio.EstadoOrden.pendiente,
                OrdenServicio.EstadoOrden.en_proceso,
                OrdenServicio.EstadoOrden.completado));
        return "ordenes/diagnostico";
    }

    @PostMapping("/diagnostico/{id}")
    public String guardarDiagnostico(@PathVariable Integer id,
                                     @RequestParam(required = false) String diagnostico,
                                     @RequestParam(required = false) OrdenServicio.EstadoOrden estado,
                                     HttpSession session, RedirectAttributes redirectAttributes) {
        Usuario usuario = usuarioSesion(session);
        OrdenServicio orden = ordenService.obtenerPorId(id);

        if (orden == null) {
            redirectAttributes.addFlashAttribute("error", "La orden #" + id + " no existe");
            return "redirect:/tecnico";
        }
        if (!puedeVerOrden(usuario, orden)) {
            redirectAttributes.addFlashAttribute("error", "Esta orden no está asignada a usted");
            return "redirect:/tecnico";
        }
        if (orden.isEntregado()) {
            redirectAttributes.addFlashAttribute("error", "La orden ya fue entregada y no admite cambios");
            return "redirect:/tecnico";
        }

        ordenService.actualizarDiagnostico(id, diagnostico);
        if (estado != null && estado != OrdenServicio.EstadoOrden.entregado) {
            ordenService.actualizarEstado(id, estado);
        }

        redirectAttributes.addFlashAttribute("success", "Diagnóstico actualizado");
        if (usuario != null && usuario.isTecnico()) {
            return "redirect:/tecnico";
        }
        return "redirect:/ordenes/id/" + id;
    }

    /** El técnico marca el avance de una orden asignada. */
    @PostMapping("/avance/{id}")
    public String marcarAvance(@PathVariable Integer id,
                               @RequestParam OrdenServicio.EstadoOrden estado,
                               HttpSession session, RedirectAttributes redirectAttributes) {
        Usuario usuario = usuarioSesion(session);
        OrdenServicio orden = ordenService.obtenerPorId(id);

        if (orden == null) {
            redirectAttributes.addFlashAttribute("error", "La orden #" + id + " no existe");
            return "redirect:/tecnico";
        }
        if (!puedeVerOrden(usuario, orden)) {
            redirectAttributes.addFlashAttribute("error", "Esta orden no está asignada a usted");
            return "redirect:/tecnico";
        }
        if (estado != OrdenServicio.EstadoOrden.en_proceso
                && estado != OrdenServicio.EstadoOrden.completado) {
            redirectAttributes.addFlashAttribute("error", "Estado de avance no permitido");
            return "redirect:/tecnico";
        }
        if (orden.isEntregado()) {
            redirectAttributes.addFlashAttribute("error", "La orden ya fue entregada y no admite cambios");
            return "redirect:/tecnico";
        }

        ordenService.actualizarEstado(id, estado);
        redirectAttributes.addFlashAttribute("success",
                estado == OrdenServicio.EstadoOrden.completado
                        ? "Orden #" + id + " marcada como completada"
                        : "Orden #" + id + " puesta en progreso");
        return "redirect:/tecnico";
    }
    
    @GetMapping("/tecnico") 
    public String ordenesTecnico(Model model, HttpSession session) {
        verificarAutenticacion(session);
        Usuario usuario = usuarioSesion(session);
        if (usuario == null || !usuario.isTecnico()) return "redirect:/ordenes";
        return "redirect:/tecnico";
    }

    @GetMapping("/editar/{id}")
    public String mostrarFormularioEditarOrden(@PathVariable Integer id, Model model, HttpSession session) {
        verificarAutenticacion(session);
        
        OrdenServicio orden = ordenService.obtenerPorId(id);
        if (orden == null) {
            return "redirect:/ordenes?error=Orden no encontrada";
        }
        
        model.addAttribute("orden", orden);
        model.addAttribute("tecnicos", usuarioService.listarTecnicosActivos());
        model.addAttribute("servicios", catalogoServicioService.listarActivos());
        model.addAttribute("recepcionistas", usuarioService.listarRecepcionistasActivos());
        
        // Si quieres mostrar los servicios ya seleccionados
        List<DetalleServicio> detalles = detalleServicioService.listarPorOrden(id);
        List<Integer> serviciosSeleccionados = detalles.stream()
            .map(d -> d.getServicio().getIdServicio())
            .collect(Collectors.toList());
        
        model.addAttribute("serviciosSeleccionados", serviciosSeleccionados);
        
        return "ordenes/form"; // Mismo template que para nueva orden
    }

    @GetMapping("/eliminar/{id}")
    public String eliminarOrden(@PathVariable Integer id, HttpSession session, RedirectAttributes redirectAttributes) {
        verificarAutenticacion(session);
        
        try {
            ordenService.eliminar(id);
            redirectAttributes.addFlashAttribute("mensaje", "Orden eliminada exitosamente");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Error al eliminar la orden: " + e.getMessage());
        }
        
        return "redirect:/ordenes";
    }
}