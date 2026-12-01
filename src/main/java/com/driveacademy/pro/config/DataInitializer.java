package com.driveacademy.pro.config;

import com.driveacademy.pro.model.Rol;
import com.driveacademy.pro.model.Usuario;
import com.driveacademy.pro.model.Vehiculo;
import com.driveacademy.pro.repository.RolRepository;
import com.driveacademy.pro.repository.UsuarioRepository;
import com.driveacademy.pro.repository.VehiculoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Datos iniciales del sistema (sin usuarios de prueba):
 * - Los 4 roles, si no existen.
 * - Un único administrador, cuyos datos vienen de variables de entorno
 *   (ADMIN_EMAIL, ADMIN_PASSWORD, ADMIN_NOMBRE). Si ADMIN_PASSWORD cambia,
 *   la clave del administrador se actualiza en el siguiente arranque.
 * - La flota inicial de 3 vehículos, si la tabla está vacía.
 * Los demás usuarios se crean desde la aplicación: el admin crea instructores
 * y recepcionistas, y los estudiantes se registran en /registro.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final RolRepository rolRepository;
    private final UsuarioRepository usuarioRepository;
    private final VehiculoRepository vehiculoRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminNombre;

    public DataInitializer(RolRepository rolRepository,
                           UsuarioRepository usuarioRepository,
                           VehiculoRepository vehiculoRepository,
                           PasswordEncoder passwordEncoder,
                           @Value("${app.admin.email}") String adminEmail,
                           @Value("${app.admin.password}") String adminPassword,
                           @Value("${app.admin.nombre}") String adminNombre) {
        this.rolRepository = rolRepository;
        this.usuarioRepository = usuarioRepository;
        this.vehiculoRepository = vehiculoRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail == null ? "" : adminEmail.trim().toLowerCase();
        this.adminPassword = adminPassword == null ? "" : adminPassword;
        this.adminNombre = adminNombre;
    }

    @Override
    public void run(String... args) {
        for (String nombre : List.of(Rol.ADMIN, Rol.INSTRUCTOR, Rol.RECEPCIONISTA, Rol.ESTUDIANTE)) {
            if (rolRepository.findByNombre(nombre).isEmpty()) {
                rolRepository.save(new Rol(nombre));
            }
        }

        crearOActualizarAdministrador();

        if (vehiculoRepository.count() == 0) {
            vehiculoRepository.save(new Vehiculo("DAP-101", "Renault", "Sandero", "Mecánico", Vehiculo.DISPONIBLE));
            vehiculoRepository.save(new Vehiculo("DAP-202", "Chevrolet", "Onix", "Automático", Vehiculo.DISPONIBLE));
            vehiculoRepository.save(new Vehiculo("DAP-303", "Kia", "Picanto", "Mecánico", Vehiculo.DISPONIBLE));
            System.out.println(">>> DriveAcademy Pro: 3 vehículos iniciales creados.");
        }
    }

    private void crearOActualizarAdministrador() {
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            System.out.println(">>> DriveAcademy Pro: ADMIN_EMAIL / ADMIN_PASSWORD no definidos; no se crea el administrador.");
            return;
        }
        if (adminPassword.length() < 8) {
            throw new IllegalStateException("ADMIN_PASSWORD debe tener al menos 8 caracteres.");
        }

        Usuario admin = usuarioRepository.findByEmail(adminEmail).orElse(null);
        if (admin == null) {
            Rol rolAdmin = rolRepository.findByNombre(Rol.ADMIN).orElseThrow();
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
