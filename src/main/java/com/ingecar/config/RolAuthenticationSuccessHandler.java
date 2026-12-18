package com.ingecar.config;

import com.ingecar.entity.Usuario;
import com.ingecar.service.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Guarda el usuario en sesión (para las vistas y controladores existentes) y
 * redirige a cada rol a su página de inicio.
 */
@Component
public class RolAuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    @Autowired
    private UsuarioService usuarioService;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        Usuario usuario = usuarioService.obtenerPorNombreUsuario(authentication.getName());

        if (usuario == null) {
            response.sendRedirect(request.getContextPath() + "/auth/login?error");
            return;
        }

        HttpSession session = request.getSession();
        session.setAttribute("usuario", usuario);
        session.setAttribute("rol", usuario.getRol().name());

        String destino = switch (usuario.getRol()) {
            case administrador -> "/";
            case recepcionista -> "/recepcion";
            case tecnico -> "/tecnico";
            case cliente -> "/consulta";
        };

        response.sendRedirect(request.getContextPath() + destino);
    }
}
