package com.driveacademy.pro;

import com.driveacademy.pro.model.ClasePractica;
import com.driveacademy.pro.model.PagoMatricula;
import com.driveacademy.pro.model.Rol;
import com.driveacademy.pro.model.Usuario;
import com.driveacademy.pro.model.Vehiculo;
import com.driveacademy.pro.repository.ClasePracticaRepository;
import com.driveacademy.pro.repository.PagoMatriculaRepository;
import com.driveacademy.pro.repository.RolRepository;
import com.driveacademy.pro.repository.UsuarioRepository;
import com.driveacademy.pro.repository.VehiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;

/**
 * Reglas de agendamiento: fecha futura, categoría del instructor, saldo de horas y cruces de 1 hora.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:drive_academy_agenda_test;MODE=MySQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@Transactional
class AgendamientoTests {

    @Autowired private MockMvc mvc;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RolRepository rolRepository;
    @Autowired private VehiculoRepository vehiculoRepository;
    @Autowired private PagoMatriculaRepository pagoRepository;
    @Autowired private ClasePracticaRepository claseRepository;

    private Usuario estudiante;
    private Usuario estudiante2;
    private Usuario instructorB1;
    private Usuario instructorB1bis;
    private Usuario instructorC1;
    private Usuario recepcion;
    private Vehiculo vehiculo;
    private LocalDateTime manana10;

    @BeforeEach
    void preparar() {
        estudiante = crear("Ana Estudiante", "ana@test.com", "B1", Rol.ESTUDIANTE);
        estudiante2 = crear("Beto Estudiante", "beto@test.com", "B1", Rol.ESTUDIANTE);
        instructorB1 = crear("Inés Instructora", "ines@test.com", "B1", Rol.INSTRUCTOR);
        instructorB1bis = crear("Omar Instructor", "omar@test.com", "B1", Rol.INSTRUCTOR);
        instructorC1 = crear("Carlos Camiones", "carlos@test.com", "C1", Rol.INSTRUCTOR);
        recepcion = crear("Rita Recepción", "rita@test.com", null, Rol.RECEPCIONISTA);
        vehiculo = vehiculoRepository.save(new Vehiculo("TST-001", "Renault", "Logan", "Mecánico", Vehiculo.DISPONIBLE));
        pagar(estudiante, 2);
        pagar(estudiante2, 2);
        manana10 = LocalDateTime.now().plusDays(1).truncatedTo(ChronoUnit.DAYS).withHour(10);
    }

    private Usuario crear(String nombre, String email, String licencia, String rol) {
        Rol r = rolRepository.findByNombre(rol).orElseGet(() -> rolRepository.save(new Rol(rol)));
        return usuarioRepository.save(new Usuario(nombre, email, "{noop}x", licencia, r));
    }

    private void pagar(Usuario e, int horas) {
        pagoRepository.save(new PagoMatricula(e, recepcion != null ? recepcion : e, "Paquete", 100000.0, horas, LocalDateTime.now()));
    }

    private ResultActions agendar(Usuario quien, Usuario instructor, LocalDateTime fecha) throws Exception {
        return mvc.perform(post("/estudiante/clases/agendar").with(csrf())
                .with(user(quien.getEmail()).roles("ESTUDIANTE"))
                .param("instructorId", instructor.getId().toString())
                .param("vehiculoId", vehiculo.getId().toString())
                .param("fechaHora", fecha.toString())
                .param("tema", "Conducción urbana"));
    }

    @Test
    void agendaUnaClaseValidaYDescuentaUnaHora() throws Exception {
        agendar(estudiante, instructorB1, manana10)
                .andExpect(flash().attribute("exito", containsString("agendada")));

        assertThat(claseRepository.findByEstudianteIdOrderByFechaHoraDesc(estudiante.getId())).hasSize(1);
        mvc.perform(get("/estudiante/dashboard").with(user(estudiante.getEmail()).roles("ESTUDIANTE")))
                .andExpect(content().string(containsString("1 h")))
                .andExpect(content().string(containsString("2 pagadas · 1 usadas o agendadas")));
    }

    @Test
    void rechazaFechasPasadas() throws Exception {
        agendar(estudiante, instructorB1, LocalDateTime.now().minusHours(2))
                .andExpect(flash().attribute("error", containsString("posterior al momento actual")));
    }

    @Test
    void rechazaInstructorDeOtraCategoria() throws Exception {
        agendar(estudiante, instructorC1, manana10)
                .andExpect(flash().attribute("error", containsString("no enseña la categoría B1")));
    }

    @Test
    void rechazaSiNoHayHorasDisponibles() throws Exception {
        Usuario sinPago = crear("Sara Sin Pago", "sara@test.com", "B1", Rol.ESTUDIANTE);
        agendar(sinPago, instructorB1, manana10)
                .andExpect(flash().attribute("error", containsString("No tienes horas disponibles")));
    }

    @Test
    void elSaldoSeAgotaConLasClasesAgendadas() throws Exception {
        agendar(estudiante, instructorB1, manana10).andExpect(flash().attribute("exito", containsString("agendada")));
        agendar(estudiante, instructorB1, manana10.plusHours(2)).andExpect(flash().attribute("exito", containsString("agendada")));
        agendar(estudiante, instructorB1, manana10.plusHours(4))
                .andExpect(flash().attribute("error", containsString("No tienes horas disponibles")));
    }

    @Test
    void detectaCrucesDeMediaHoraConElMismoVehiculo() throws Exception {
        agendar(estudiante, instructorB1, manana10).andExpect(flash().attribute("exito", containsString("agendada")));
        // Otro estudiante, otro instructor, mismo vehículo 30 minutos después: se solapa.
        agendar(estudiante2, instructorB1bis, manana10.plusMinutes(30))
                .andExpect(flash().attribute("error", containsString("el vehículo TST-001 ya tiene una clase")));
        // Justo una hora después ya no se solapa.
        agendar(estudiante2, instructorB1bis, manana10.plusHours(1))
                .andExpect(flash().attribute("exito", containsString("agendada")));
    }

    @Test
    void detectaCrucesDelInstructor() throws Exception {
        Vehiculo otro = vehiculoRepository.save(new Vehiculo("TST-002", "Kia", "Rio", "Automático", Vehiculo.DISPONIBLE));
        agendar(estudiante, instructorB1, manana10).andExpect(flash().attribute("exito", containsString("agendada")));
        mvc.perform(post("/estudiante/clases/agendar").with(csrf())
                        .with(user(estudiante2.getEmail()).roles("ESTUDIANTE"))
                        .param("instructorId", instructorB1.getId().toString())
                        .param("vehiculoId", otro.getId().toString())
                        .param("fechaHora", manana10.plusMinutes(45).toString())
                        .param("tema", "Parqueo"))
                .andExpect(flash().attribute("error", containsString("el instructor Inés Instructora ya tiene una clase")));
    }

    @Test
    void cancelarDevuelveLaHoraAlSaldo() throws Exception {
        agendar(estudiante, instructorB1, manana10);
        agendar(estudiante, instructorB1, manana10.plusHours(2));
        ClasePractica clase = claseRepository.findByEstudianteIdOrderByFechaHoraDesc(estudiante.getId()).get(0);

        mvc.perform(post("/estudiante/clases/" + clase.getId() + "/cancelar").with(csrf())
                        .with(user(estudiante.getEmail()).roles("ESTUDIANTE")))
                .andExpect(flash().attribute("exito", containsString("vuelve a tu saldo")));
        agendar(estudiante, instructorB1, manana10.plusHours(4))
                .andExpect(flash().attribute("exito", containsString("agendada")));
    }

    @Test
    void recepcionAplicaLasMismasReglas() throws Exception {
        Usuario sinPago = crear("Sara Sin Pago", "sara@test.com", "B1", Rol.ESTUDIANTE);
        mvc.perform(post("/recepcion/clases/asignar").with(csrf())
                        .with(user(recepcion.getEmail()).roles("RECEPCIONISTA"))
                        .param("estudianteId", sinPago.getId().toString())
                        .param("instructorId", instructorB1.getId().toString())
                        .param("vehiculoId", vehiculo.getId().toString())
                        .param("fechaHora", manana10.toString())
                        .param("tema", "Vía urbana"))
                .andExpect(flash().attribute("error", containsString("no tiene horas disponibles")));

        mvc.perform(post("/recepcion/clases/asignar").with(csrf())
                        .with(user(recepcion.getEmail()).roles("RECEPCIONISTA"))
                        .param("estudianteId", estudiante.getId().toString())
                        .param("instructorId", instructorC1.getId().toString())
                        .param("vehiculoId", vehiculo.getId().toString())
                        .param("fechaHora", manana10.toString())
                        .param("tema", "Vía urbana"))
                .andExpect(flash().attribute("error", containsString("no enseña la categoría B1")));
    }

    @Test
    void adminPuedeCrearEstudiantesPeroNoInstructoresSinCategoria() throws Exception {
        Usuario admin = crear("Admin", "admin2@test.com", null, Rol.ADMIN);
        mvc.perform(post("/admin/usuarios/guardar").with(csrf())
                        .with(user(admin.getEmail()).roles("ADMIN"))
                        .param("nombreCompleto", "Nuevo Estudiante")
                        .param("email", "nuevo@test.com")
                        .param("password", "secreta1")
                        .param("rolNombre", Rol.ESTUDIANTE)
                        .param("licenciaCategoria", "A2"))
                .andExpect(flash().attribute("exito", containsString("Estudiante")));
        assertThat(usuarioRepository.findByEmail("nuevo@test.com")).isPresent();

        mvc.perform(post("/admin/usuarios/guardar").with(csrf())
                        .with(user(admin.getEmail()).roles("ADMIN"))
                        .param("nombreCompleto", "Instructor Sin Categoria")
                        .param("email", "sincat@test.com")
                        .param("password", "secreta1")
                        .param("rolNombre", Rol.INSTRUCTOR)
                        .param("licenciaCategoria", ""))
                .andExpect(flash().attribute("error", containsString("debe tener la categoría")));
    }
}
