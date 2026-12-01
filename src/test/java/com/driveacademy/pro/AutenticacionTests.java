package com.driveacademy.pro;

import com.driveacademy.pro.model.Rol;
import com.driveacademy.pro.model.Usuario;
import com.driveacademy.pro.repository.RolRepository;
import com.driveacademy.pro.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.TestExecutionEvent;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * El sistema ya no precarga usuarios de prueba: solo el administrador definido en
 * app.admin.* (ver src/test/resources/application.properties). Las cuentas de los
 * demás roles se crean aquí antes de cada prueba.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AutenticacionTests {

    static final String ADMIN_EMAIL = "admin@driveacademy.com";
    static final String ADMIN_CLAVE = "AdminTest_2026";
    static final String CLAVE = "Clave_2026";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void crearCuentasDeLosRoles() {
        crearSiNoExiste("Carlos Instructor", "instructor@test.com", "C1", Rol.INSTRUCTOR);
        crearSiNoExiste("Laura Recepción", "recepcion@test.com", null, Rol.RECEPCIONISTA);
        crearSiNoExiste("Andrés Estudiante", "estudiante@test.com", "B1", Rol.ESTUDIANTE);
    }

    private void crearSiNoExiste(String nombre, String email, String licencia, String rol) {
        if (!usuarioRepository.existsByEmail(email)) {
            Rol r = rolRepository.findByNombre(rol).orElseGet(() -> rolRepository.save(new Rol(rol)));
            usuarioRepository.save(new Usuario(nombre, email, passwordEncoder.encode(CLAVE), licencia, r));
        }
    }

    @Test
    void cadaRolEsRedirigidoASuDashboard() throws Exception {
        mvc.perform(formLogin("/login").userParameter("email").user(ADMIN_EMAIL).password(ADMIN_CLAVE))
                .andExpect(redirectedUrl("/admin/dashboard"));
        mvc.perform(formLogin("/login").userParameter("email").user("instructor@test.com").password(CLAVE))
                .andExpect(redirectedUrl("/instructor/dashboard"));
        mvc.perform(formLogin("/login").userParameter("email").user("recepcion@test.com").password(CLAVE))
                .andExpect(redirectedUrl("/recepcion/dashboard"));
        mvc.perform(formLogin("/login").userParameter("email").user("estudiante@test.com").password(CLAVE))
                .andExpect(redirectedUrl("/estudiante/dashboard"));
    }

    @Test
    void contrasenaIncorrectaVuelveAlLoginConError() throws Exception {
        mvc.perform(formLogin("/login").userParameter("email").user(ADMIN_EMAIL).password("mala"))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void sinSesionSeRedirigeAlLogin() throws Exception {
        mvc.perform(get("/admin/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/login"));
    }

    @Test
    void paginasPublicasCargan() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().string(containsString("¡Toma las riendas de la vía!")))
                .andExpect(content().string(containsString("Iniciar sesión")))
                .andExpect(content().string(containsString("/login")));
        mvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Crea tu cuenta de estudiante")));
        mvc.perform(get("/registro")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Registro de nuevos estudiantes")));
        mvc.perform(get("/css/neumorphism.css")).andExpect(status().isOk());
    }

    @Test
    void elLoginNoMuestraUsuariosDePrueba() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Acceso rápido"))))
                .andExpect(content().string(not(containsString("@driveacademy.com"))))
                .andExpect(content().string(not(containsString("login.js"))));
    }

    @Test
    @WithUserDetails(value = ADMIN_EMAIL, setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void adminVeSuDashboard() throws Exception {
        mvc.perform(get("/admin/dashboard")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Administrador General")))
                .andExpect(content().string(containsString("Usuarios registrados")));
    }

    @Test
    @WithUserDetails(value = "instructor@test.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void instructorVeSuDashboard() throws Exception {
        mvc.perform(get("/instructor/dashboard")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Carlos Instructor")));
    }

    @Test
    @WithUserDetails(value = "recepcion@test.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void recepcionVeSuDashboard() throws Exception {
        mvc.perform(get("/recepcion/dashboard")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Historial de pagos")));
    }

    @Test
    @WithUserDetails(value = "estudiante@test.com", setupBefore = TestExecutionEvent.TEST_EXECUTION)
    void estudianteVeSuDashboardYNoElDeAdmin() throws Exception {
        mvc.perform(get("/estudiante/dashboard")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Andrés Estudiante")));
        mvc.perform(get("/admin/dashboard"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/acceso-denegado"));
    }

    @Test
    void cerrarSesionFuncionaAunqueLaSesionHayaExpirado() throws Exception {
        // Sin token CSRF (formulario abierto antes de que la sesión venciera).
        mvc.perform(post("/logout"))
                .andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    void formularioConSesionVencidaVuelveAlLogin() throws Exception {
        mvc.perform(post("/estudiante/clases/agendar").param("tema", "x"))
                .andExpect(redirectedUrl("/login?expirado"));
        mvc.perform(get("/login?expirado")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Tu sesión expiró")));
    }

    @Test
    void registroCreaUnEstudianteQuePuedeIniciarSesion() throws Exception {
        mvc.perform(post("/registro").with(csrf())
                        .param("nombreCompleto", "María López")
                        .param("email", "Maria@Test.com")
                        .param("licenciaCategoria", "B1")
                        .param("password", "secreta1"))
                .andExpect(redirectedUrl("/login?registrado"));

        Usuario creado = usuarioRepository.findByEmail("maria@test.com").orElseThrow();
        assertThat(creado.getRol().getNombre()).isEqualTo("ROLE_ESTUDIANTE");
        assertThat(creado.getPassword()).startsWith("$2a$");

        mvc.perform(formLogin("/login").userParameter("email").user("maria@test.com").password("secreta1"))
                .andExpect(redirectedUrl("/estudiante/dashboard"));
    }

    @Test
    void registroRechazaEmailDuplicado() throws Exception {
        mvc.perform(post("/registro").with(csrf())
                        .param("nombreCompleto", "Otro Admin")
                        .param("email", ADMIN_EMAIL)
                        .param("password", "123456"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ya existe una cuenta")));
    }
}
