package com.ingecar.service;

import com.ingecar.entity.Usuario;
import com.ingecar.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UsuarioService implements UserDetailsPasswordService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public Usuario autenticar(String nombreUsuario, String password) {
        Usuario usuario = obtenerPorNombreUsuario(nombreUsuario);
        if (usuario != null && passwordEncoder.matches(password, usuario.getPassword())) {
            return usuario;
        }
        return null;
    }

    /**
     * Spring Security lo llama tras un login exitoso si la contraseña almacenada
     * usa un esquema antiguo (texto plano o {noop}). La reemplaza por BCrypt.
     */
    @Override
    public UserDetails updatePassword(UserDetails user, String newPassword) {
        Usuario usuario = usuarioRepository.findByNombreUsuario(user.getUsername());
        if (usuario == null) {
            return user;
        }
        usuario.setPassword(newPassword);
        usuarioRepository.save(usuario);

        return User.withUsername(usuario.getNombreUsuario())
                .password(newPassword)
                .authorities(user.getAuthorities())
                .disabled(!usuario.isActivo())
                .build();
    }

    /**
     * Migra al arrancar cualquier contraseña heredada que siga en texto plano.
     */
    @Transactional
    public int migrarPasswordsEnTextoPlano() {
        int migrados = 0;
        for (Usuario usuario : usuarioRepository.findAll()) {
            String password = usuario.getPassword();
            if (password != null && !estaCodificada(password)) {
                usuario.setPassword(passwordEncoder.encode(password));
                usuarioRepository.save(usuario);
                migrados++;
            }
        }
        return migrados;
    }

    public Usuario obtenerPorId(Integer id) {
        return usuarioRepository.findById(id).orElse(null);
    }
    
    public Usuario obtenerPorNombreUsuario(String nombreUsuario) {
        return usuarioRepository.findByNombreUsuario(nombreUsuario);
    }
    
    public List<Usuario> listarTodos() {
        return usuarioRepository.findAll();
    }
    
    public List<Usuario> listarTecnicosActivos() {
        return usuarioRepository.findByRolAndEstado(Usuario.Rol.tecnico, Usuario.Estado.activo);
    }
    
    public List<Usuario> listarRecepcionistasActivos() {
        return usuarioRepository.findByRolAndEstado(Usuario.Rol.recepcionista, Usuario.Estado.activo);
    }
    
    public Usuario guardar(Usuario usuario) {
        if (usuario.getIdUsuario() != null && 
            (usuario.getPassword() == null || usuario.getPassword().trim().isEmpty())) {
            
            Usuario usuarioExistente = obtenerPorId(usuario.getIdUsuario());
            if (usuarioExistente != null) {
                usuario.setPassword(usuarioExistente.getPassword());
            }
        } else if (usuario.getPassword() != null
                && !usuario.getPassword().trim().isEmpty()
                && !estaCodificada(usuario.getPassword())) {
            usuario.setPassword(passwordEncoder.encode(usuario.getPassword()));
        }
        
        return usuarioRepository.save(usuario);
    }
    
    public void eliminar(Integer id) {
        usuarioRepository.deleteById(id);
    }
    
    public boolean existeNombreUsuario(String nombreUsuario) {
        return usuarioRepository.findByNombreUsuario(nombreUsuario) != null;
    }

    private boolean estaCodificada(String password) {
        return password.startsWith("{")
                || password.startsWith("$2a$")
                || password.startsWith("$2b$")
                || password.startsWith("$2y$");
    }
}
