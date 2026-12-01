package com.driveacademy.pro;

import com.driveacademy.pro.config.DataInitializer;
import com.driveacademy.pro.model.Usuario;
import com.driveacademy.pro.repository.RolRepository;
import com.driveacademy.pro.repository.UsuarioRepository;
import com.driveacademy.pro.repository.VehiculoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Simula el arranque en Railway sobre una base vacía, con ADMIN_EMAIL y ADMIN_PASSWORD propios.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:drive_academy_prod_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "app.admin.email=Direccion@MiAcademia.com",
        "app.admin.password=ClaveSegura_2026",
        "app.admin.nombre=Dirección Académica"
})
class ModoProduccionTests {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private VehiculoRepository vehiculoRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private DataInitializer dataInitializer;

    @Test
    void soloSeCreaElAdministradorConfigurado() {
        assertThat(usuarioRepository.count()).isEqualTo(1);
        Usuario admin = usuarioRepository.findByEmail("direccion@miacademia.com").orElseThrow();
        assertThat(admin.getNombreCompleto()).isEqualTo("Dirección Académica");
        assertThat(admin.getRol().getNombre()).isEqualTo("ROLE_ADMIN");
        assertThat(passwordEncoder.matches("ClaveSegura_2026", admin.getPassword())).isTrue();
        assertThat(usuarioRepository.findByEmail("instructor@driveacademy.com")).isEmpty();
        assertThat(usuarioRepository.findByEmail("estudiante@driveacademy.com")).isEmpty();
    }

    @Test
    void noSePrecarganVehiculosNiOtrosRoles() {
        assertThat(vehiculoRepository.count()).isZero();
        assertThat(rolRepository.findAll()).extracting("nombre").containsExactly("ROLE_ADMIN");
    }

    @Test
    void siCambiaLaClaveDelAdminSeActualizaAlArrancar() throws Exception {
        Usuario admin = usuarioRepository.findByEmail("direccion@miacademia.com").orElseThrow();
        admin.setPassword(passwordEncoder.encode("ClaveVieja_123"));
        usuarioRepository.save(admin);

        dataInitializer.run();

        String hash = usuarioRepository.findByEmail("direccion@miacademia.com").orElseThrow().getPassword();
        assertThat(passwordEncoder.matches("ClaveVieja_123", hash)).isFalse();
        assertThat(passwordEncoder.matches("ClaveSegura_2026", hash)).isTrue();
        assertThat(usuarioRepository.count()).isEqualTo(1);
    }
}
