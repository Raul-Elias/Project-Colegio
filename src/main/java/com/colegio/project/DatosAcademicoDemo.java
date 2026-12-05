package com.colegio.project;

import com.colegio.project.model.*;
import com.colegio.project.repository.*;
import com.colegio.project.service.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Colegio de prueba en miniatura (solo con colegio.demo=true y sin grados creados):
 * 2 grados, 3 secciones, 6 cursos, 3 docentes con horario y 12 alumnos matriculados.
 * Todas las cuentas usan como clave inicial el DNI y piden cambiarla en el primer ingreso.
 */
@Component
@Order(3)
public class DatosAcademicoDemo implements CommandLineRunner {

    @Value("${colegio.demo:false}") private boolean demo;

    @Autowired private GradoRepository grados;
    @Autowired private SeccionRepository secciones;
    @Autowired private CursoRepository cursos;
    @Autowired private DocenteRepository docentes;
    @Autowired private AlumnoRepository alumnos;
    @Autowired private MatriculaRepository matriculas;
    @Autowired private HorarioRepository horarios;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private AuthService auth;

    @Override
    public void run(String... args) {
        if (!demo || grados.count() > 0) return;
        int anio = LocalDate.now().getYear();

        // "Profesor Demo" de la versión anterior: se quita si no tiene clases
        docentes.findByDni("40000001").ifPresent(d -> {
            if (!horarios.existsByDocente_Id(d.getId())) {
                usuarios.findByCorreo(d.getCorreo()).ifPresent(usuarios::delete);
                docentes.delete(d);
            }
        });

        // Grados, secciones y cursos
        Grado g1 = grado("1° Año");
        Grado g2 = grado("2° Año");
        Seccion s1A = seccion("A", g1);
        Seccion s1B = seccion("B", g1);
        Seccion s2A = seccion("A", g2);

        String[] materias = {"Matemática", "Comunicación", "Ciencia y Tecnología"};
        Curso[][] curso = new Curso[2][3]; // [grado][materia]
        Grado[] gs = {g1, g2};
        for (int g = 0; g < 2; g++) {
            for (int m = 0; m < 3; m++) {
                Curso c = new Curso();
                c.setNombre(materias[m]);
                c.setGrado(gs[g]);
                curso[g][m] = cursos.save(c);
            }
        }

        // Docentes (clave inicial = DNI)
        Docente carlos = docente("41000001", "Carlos Mendoza Ríos", "Matemática", "carlos.mendoza@colegio.com", "987000001");
        Docente rosa = docente("41000002", "Rosa Paredes Luna", "Comunicación", "rosa.paredes@colegio.com", "987000002");
        Docente jorge = docente("41000003", "Jorge Salas Vega", "Ciencia y Tecnología", "jorge.salas@colegio.com", "987000003");

        // Horarios (sin cruces de docente ni de sección)
        horario(anio, s1A, curso[0][0], carlos, "LUNES", "08:00", "09:30");
        horario(anio, s1B, curso[0][0], carlos, "LUNES", "09:45", "11:15");
        horario(anio, s2A, curso[1][0], carlos, "MIERCOLES", "08:00", "09:30");
        horario(anio, s1A, curso[0][1], rosa, "MARTES", "08:00", "09:30");
        horario(anio, s1B, curso[0][1], rosa, "MARTES", "09:45", "11:15");
        horario(anio, s2A, curso[1][1], rosa, "JUEVES", "08:00", "09:30");
        horario(anio, s1A, curso[0][2], jorge, "MIERCOLES", "09:45", "11:15");
        horario(anio, s1B, curso[0][2], jorge, "VIERNES", "08:00", "09:30");
        horario(anio, s2A, curso[1][2], jorge, "VIERNES", "09:45", "11:15");

        // 12 alumnos: 5 en 1°A, 4 en 1°B y 3 en 2°A
        String[][] datos = {
            {"80000001", "Mateo", "Quispe Ramos", "1° Año"}, {"80000002", "Camila", "Vega Torres", "1° Año"},
            {"80000003", "Lucas", "Flores Rojas", "1° Año"}, {"80000004", "Valeria", "Huamán Paredes", "1° Año"},
            {"80000005", "Diego", "Navarro Cárdenas", "1° Año"}, {"80000006", "Adriana", "Mendoza Zavaleta", "1° Año"},
            {"80000007", "Sofía", "Rojas Vega", "1° Año"}, {"80000008", "Joaquín", "Torres Flores", "1° Año"},
            {"80000009", "Alonso", "Ramos Huamán", "1° Año"}, {"80000010", "Isabella", "Paredes Navarro", "2° Año"},
            {"80000011", "Santiago", "Cárdenas Quispe", "2° Año"}, {"80000012", "Luciana", "Zavaleta Mendoza", "2° Año"}
        };
        Seccion[] destino = {s1A, s1A, s1A, s1A, s1A, s1B, s1B, s1B, s1B, s2A, s2A, s2A};
        for (int i = 0; i < datos.length; i++) {
            Alumno a = new Alumno();
            a.setDni(datos[i][0]);
            a.setNombres(datos[i][1]);
            a.setApellido(datos[i][2]);
            a.setGrado(datos[i][3]);
            a.setPromedio(13.0 + (i % 5));
            a.setAsistencia(95.0);
            a.setContinuidad("CONTINUA");
            a.setFechaMatricula(LocalDate.now());
            a = alumnos.save(a);

            Matricula m = new Matricula();
            m.setAlumno(a);
            m.setSeccion(destino[i]);
            m.setAnioEscolar(anio);
            m.setEstado(Matricula.ACTIVA);
            m.setFechaMatricula(LocalDate.now());
            matriculas.save(m);

            auth.crearSiNoExiste(a.getDni() + "@colegio.com", a.getDni(), "ESTUDIANTE");
        }

        System.out.println(">>> Colegio demo cargado.");
        System.out.println(">>>   Docentes : carlos.mendoza@colegio.com / 41000001");
        System.out.println(">>>              rosa.paredes@colegio.com   / 41000002");
        System.out.println(">>>              jorge.salas@colegio.com    / 41000003");
        System.out.println(">>>   Alumnos  : 80000001@colegio.com ... 80000012@colegio.com (clave = su DNI)");
    }

    private Grado grado(String nombre) {
        Grado g = new Grado();
        g.setNombre(nombre);
        g.setNivel("SECUNDARIA");
        return grados.save(g);
    }

    private Seccion seccion(String nombre, Grado grado) {
        Seccion s = new Seccion();
        s.setNombre(nombre);
        s.setGrado(grado);
        return secciones.save(s);
    }

    private Docente docente(String dni, String nombres, String esp, String correo, String tel) {
        Docente d = docentes.save(new Docente(null, dni, nombres, esp, correo, tel));
        auth.crearSiNoExiste(correo, dni, "DOCENTE");
        return d;
    }

    private void horario(int anio, Seccion s, Curso c, Docente d, String dia, String ini, String fin) {
        Horario h = new Horario();
        h.setAnioEscolar(anio);
        h.setSeccion(s);
        h.setCurso(c);
        h.setDocente(d);
        h.setDiaSemana(dia);
        h.setHoraInicio(LocalTime.parse(ini));
        h.setHoraFin(LocalTime.parse(fin));
        horarios.save(h);
    }
}
