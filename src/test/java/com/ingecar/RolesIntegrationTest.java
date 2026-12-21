package com.ingecar;

import com.ingecar.entity.CatalogoServicio;
import com.ingecar.entity.Cliente;
import com.ingecar.entity.DetalleServicio;
import com.ingecar.entity.OrdenServicio;
import com.ingecar.entity.Usuario;
import com.ingecar.entity.Vehiculo;
import com.ingecar.repository.CatalogoServicioRepository;
import com.ingecar.repository.ClienteRepository;
import com.ingecar.repository.DetalleServicioRepository;
import com.ingecar.repository.OrdenServicioRepository;
import com.ingecar.repository.UsuarioRepository;
import com.ingecar.repository.VehiculoRepository;
import com.ingecar.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifica la matriz de permisos por rol y la generación del PDF de factura.
 * Se ejecuta con H2 en memoria (ver src/test/resources/application.properties).
 */
@SpringBootTest
@AutoConfigureMockMvc
class RolesIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ClienteRepository clienteRepository;
    @Autowired private VehiculoRepository vehiculoRepository;
    @Autowired private OrdenServicioRepository ordenRepository;
    @Autowired private CatalogoServicioRepository catalogoRepository;
    @Autowired private DetalleServicioRepository detalleRepository;
    @Autowired private UsuarioService usuarioService;

    private String unico() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private Usuario crearUsuario(Usuario.Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setNombreUsuario("u_" + rol.name() + "_" + unico());
        usuario.setPassword("pass123");
        usuario.setNombreCompleto("Usuario " + rol.name());
        usuario.setRol(rol);
        usuario.setEstado(Usuario.Estado.activo);
        return usuarioRepository.save(usuario);
    }

    private Cliente crearCliente() {
        Cliente cliente = new Cliente();
        cliente.setDni("DNI" + unico());
        cliente.setNombreCompleto("Cliente de Prueba");
        cliente.setTelefono("999888777");
        cliente.setEmail("cliente@ingecar.pe");
        cliente.setDireccion("Juliaca");
        cliente.setEstado(Cliente.Estado.activo);
        return clienteRepository.save(cliente);
    }

    private Vehiculo crearVehiculo(Cliente cliente) {
        Vehiculo vehiculo = new Vehiculo();
        vehiculo.setCliente(cliente);
        vehiculo.setPlaca("T" + unico().substring(0, 6).toUpperCase());
        vehiculo.setMarca("Toyota");
        vehiculo.setModelo("Corolla");
        vehiculo.setAnio(2020);
        vehiculo.setColor("Blanco");
        vehiculo.setKilometraje(45000);
        return vehiculoRepository.save(vehiculo);
    }

    private OrdenServicio crearOrden(Vehiculo vehiculo, Usuario tecnico, OrdenServicio.EstadoOrden estado) {
        OrdenServicio orden = new OrdenServicio(vehiculo);
        orden.setTecnicoAsignado(tecnico);
        orden.setEstado(estado);
        orden.setDiagnostico("Diagnóstico inicial de prueba");
        return ordenRepository.save(orden);
    }

    private MockHttpSession login(String usuario, String password, String destinoEsperado) throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(post("/auth/login")
                        .session(session)
                        .with(csrf())
                        .param("nombreUsuario", usuario)
                        .param("password", password))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(destinoEsperado));
        return session;
    }

    @Test
    void passwordEnTextoPlanoSeMigraABcryptAlIniciarSesion() throws Exception {
        Usuario usuario = crearUsuario(Usuario.Rol.recepcionista);
        assertFalse(usuario.getPassword().startsWith("{bcrypt}"));

        login(usuario.getNombreUsuario(), "pass123", "/recepcion");

        Usuario migrado = usuarioRepository.findById(usuario.getIdUsuario()).orElseThrow();
        assertTrue(migrado.getPassword().startsWith("{bcrypt}"));

        // El segundo inicio de sesión ya valida contra el hash BCrypt
        login(usuario.getNombreUsuario(), "pass123", "/recepcion");
    }

    @Test
    void usuarioNuevoSeGuardaConPasswordBcrypt() throws Exception {
        Usuario usuario = new Usuario();
        usuario.setNombreUsuario("nuevo_" + unico());
        usuario.setPassword("secreto123");
        usuario.setNombreCompleto("Usuario Nuevo");
        usuario.setRol(Usuario.Rol.recepcionista);

        Usuario guardado = usuarioService.guardar(usuario);

        assertTrue(guardado.getPassword().startsWith("{bcrypt}"));
        login(guardado.getNombreUsuario(), "secreto123", "/recepcion");
    }

    @Test
    void loginEsPublicoYLosAnonimosVanAlLogin() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/auth/login"));

        mockMvc.perform(get("/auth/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Acceso al Sistema Interno")))
                .andExpect(content().string(containsString("_csrf")))
                .andExpect(content().string(containsString("manifest.json")));
    }

    @Test
    void manifestYServiceWorkerSonPublicos() throws Exception {
        mockMvc.perform(get("/manifest.json"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("INGECAR")));

        mockMvc.perform(get("/sw.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("CACHE_NAME")));

        mockMvc.perform(get("/offline.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Reintentar")));
    }

    @Test
    void consultaPorPlacaEsPublicaPeroLaFacturaSiguePrivada() throws Exception {
        Cliente cliente = crearCliente();
        Vehiculo vehiculo = crearVehiculo(cliente);
        OrdenServicio orden = crearOrden(vehiculo, null, OrdenServicio.EstadoOrden.en_proceso);

        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(get("/consulta"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/consulta/buscar")
                        .session(session)
                        .with(csrf())
                        .param("placa", vehiculo.getPlaca()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(vehiculo.getPlaca())))
                .andExpect(content().string(containsString("Los datos personales del cliente")))
                .andExpect(content().string(not(containsString(cliente.getDni()))));

        // Aunque consultó la placa, sin autenticación no puede bajar la factura.
        mockMvc.perform(get("/factura/pdf/" + orden.getIdOrden()).session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/auth/login"));
    }

    @Test
    void adminLlegaAlDashboardYConservaAccesoTotal() throws Exception {
        MockHttpSession session = login("admin", "admin123", "/");

        mockMvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Panel de Control")));

        mockMvc.perform(get("/usuarios").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Usuarios del Sistema")));

        mockMvc.perform(get("/clientes").session(session))
                .andExpect(status().isOk());

        mockMvc.perform(get("/reportes").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Órdenes por estado")))
                .andExpect(content().string(containsString("Ingresos entregados")));

        Cliente cliente = crearCliente();
        Vehiculo vehiculo = crearVehiculo(cliente);
        OrdenServicio orden = crearOrden(vehiculo, null, OrdenServicio.EstadoOrden.en_proceso);

        mockMvc.perform(get("/ordenes/id/" + orden.getIdOrden()).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Acciones de la Orden")))
                .andExpect(content().string(containsString("Descargar Factura PDF")));
    }

    @Test
    void recepcionistaEntraASuPanelPeroNoAUsuarios() throws Exception {
        Usuario recepcionista = crearUsuario(Usuario.Rol.recepcionista);
        MockHttpSession session = login(recepcionista.getNombreUsuario(), "pass123", "/recepcion");

        mockMvc.perform(get("/recepcion").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Panel de Recepción")));

        mockMvc.perform(get("/clientes").session(session))
                .andExpect(status().isOk());

        mockMvc.perform(get("/ordenes").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Órdenes de Servicio")));

        Cliente cliente = crearCliente();
        Vehiculo vehiculo = crearVehiculo(cliente);
        OrdenServicio orden = crearOrden(vehiculo, null, OrdenServicio.EstadoOrden.completado);

        mockMvc.perform(get("/recepcion/entrega").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(vehiculo.getPlaca())))
                .andExpect(content().string(containsString("Factura")));

        mockMvc.perform(post("/ordenes/entregar/" + orden.getIdOrden()).session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/recepcion/entrega"));

        assertEquals(OrdenServicio.EstadoOrden.entregado,
                ordenRepository.findById(orden.getIdOrden()).orElseThrow().getEstado());

        mockMvc.perform(get("/factura/pdf/" + orden.getIdOrden()).session(session))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE));

        mockMvc.perform(get("/usuarios").session(session))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/consulta").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Consultar Estado del Vehículo")));

        mockMvc.perform(get("/auth/acceso-denegado").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Acceso denegado")));
    }

    @Test
    void tecnicoSoloVeYAtiendeSusOrdenesAsignadas() throws Exception {
        Usuario tecnico = crearUsuario(Usuario.Rol.tecnico);
        Usuario otroTecnico = crearUsuario(Usuario.Rol.tecnico);
        Cliente cliente = crearCliente();
        Vehiculo vehiculo = crearVehiculo(cliente);
        OrdenServicio propia = crearOrden(vehiculo, tecnico, OrdenServicio.EstadoOrden.pendiente);
        OrdenServicio ajena = crearOrden(vehiculo, otroTecnico, OrdenServicio.EstadoOrden.pendiente);

        MockHttpSession session = login(tecnico.getNombreUsuario(), "pass123", "/tecnico");

        mockMvc.perform(get("/tecnico").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Panel Técnico")))
                .andExpect(content().string(containsString(vehiculo.getPlaca())));

        mockMvc.perform(get("/tecnico/ordenes").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Mis Órdenes")));

        mockMvc.perform(post("/ordenes/entregar/" + propia.getIdOrden()).session(session).with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/factura/pdf/" + propia.getIdOrden()).session(session))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/clientes").session(session))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/ordenes/diagnostico/" + propia.getIdOrden()).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Diagnóstico y estado del trabajo")));

        mockMvc.perform(get("/ordenes/id/" + propia.getIdOrden()).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Actualizar diagnóstico")));

        mockMvc.perform(get("/ordenes/diagnostico/" + ajena.getIdOrden()).session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tecnico"));

        mockMvc.perform(post("/ordenes/avance/" + propia.getIdOrden())
                        .session(session)
                        .with(csrf())
                        .param("estado", "en_proceso"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tecnico"));

        assertEquals(OrdenServicio.EstadoOrden.en_proceso,
                ordenRepository.findById(propia.getIdOrden()).orElseThrow().getEstado());
    }

    @Test
    void clienteConsultaPorPlacaYDescargaSuFacturaPdf() throws Exception {
        Cliente cliente = crearCliente();
        Vehiculo vehiculo = crearVehiculo(cliente);
        OrdenServicio orden = crearOrden(vehiculo, null, OrdenServicio.EstadoOrden.completado);
        orden.setCostoTotal(120.0);
        ordenRepository.save(orden);

        CatalogoServicio servicio = new CatalogoServicio();
        servicio.setNombreServicio("Cambio de aceite");
        servicio.setDescripcion("Aceite sintético y filtro");
        servicio.setPrecioReferencial(120.0);
        servicio.setTiempoEstimadoHoras(1);
        catalogoRepository.save(servicio);

        detalleRepository.save(new DetalleServicio(orden, servicio, 1));

        Usuario usuarioCliente = crearUsuario(Usuario.Rol.cliente);
        MockHttpSession session = login(usuarioCliente.getNombreUsuario(), "pass123", "/consulta");

        // Sin consulta previa no puede descargar la factura
        mockMvc.perform(get("/factura/pdf/" + orden.getIdOrden()).session(session))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/consulta").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Consultar Estado del Vehículo")));

        mockMvc.perform(post("/consulta/buscar")
                        .session(session)
                        .with(csrf())
                        .param("placa", vehiculo.getPlaca()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Descargar Factura PDF")))
                .andExpect(content().string(containsString(vehiculo.getPlaca())));

        MvcResult resultado = mockMvc.perform(get("/factura/pdf/" + orden.getIdOrden()).session(session))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("inline")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("factura-" + orden.getIdOrden() + ".pdf")))
                .andReturn();

        byte[] pdf = resultado.getResponse().getContentAsByteArray();
        assertTrue(pdf.length > 100, "El PDF debe tener contenido");
        assertEquals('%', pdf[0]);
        assertEquals('P', pdf[1]);

        mockMvc.perform(get("/ordenes").session(session))
                .andExpect(status().isForbidden());
    }
}
