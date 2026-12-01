package com.driveacademy.pro.config;

import com.driveacademy.pro.model.Rol;
import com.driveacademy.pro.model.Usuario;
import com.driveacademy.pro.repository.RolRepository;
import com.driveacademy.pro.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * El sistema NO precarga datos (ni usuarios de prueba, ni vehículos, ni clases, ni pagos).
 * Lo único que se crea al arrancar es la cuenta del administrador, porque sin ella nadie
 * podría entrar. Sus datos vienen de variables de entorno (ADMIN_EMAIL, ADMIN_PASSWORD,
 * ADMIN_NOMBRE); si ADMIN_PASSWORD cambia, la clave se actualiza en el siguiente arranque.
 * Todo lo demás lo registra el administrador desde su panel. Los demás roles se crean
 * automáticamente la primera vez que se registra un usuario con ese rol.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final RolRepository rolRepository;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminNombre;

    public DataInitializer(RolRepository rolRepository,
                           UsuarioRepository usuarioRepository,
                           PasswordEncoder passwordEncoder,
                           @Value("${app.admin.email}") String adminEmail,
                           @Value("${app.admin.password}") String adminPassword,
                           @Value("${app.admin.nombre}") String adminNombre) {
        this.rolRepository = rolRepository;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail == null ? "" : adminEmail.trim().toLowerCase();
        this.adminPassword = adminPassword == null ? "" : adminPassword;
        this.adminNombre = adminNombre;
    }

    @Override
    public void run(String... args) {
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            System.out.println(">>> DriveAcademy Pro: ADMIN_EMAIL / ADMIN_PASSWORD no definidos; no se crea el administrador.");
            return;
        }
        if (adminPassword.length() < 8) {
            throw new IllegalStateException("ADMIN_PASSWORD debe tener al menos 8 caracteres.");
        }

        Usuario admin = usuarioRepository.findByEmail(adminEmail).orElse(null);
        if (admin == null) {
            Rol rolAdmin = rolRepository.findByNombre(Rol.ADMIN)
                    .orElseGet(() -> rolRepository.save(new Rol(Rol.ADMIN)));
            usuarioRepository.save(new Usuario(adminNombre, adminEmail,
                    passwordEncoder.encode(adminPassword), null, rolAdmin));
            System.out.println(">>> DriveAcademy Pro: administrador " + adminEmail + " creado.");
        } else if (!passwordEncoder.matches(adminPassword, admin.getPassword())) {
            admin.setPassword(passwordEncoder.encode(adminPassword));
            usuarioRepository.save(admin);
            System.out.println(">>> DriveAcademy Pro: clave del administrador actualizada.");
        }
    }
}
