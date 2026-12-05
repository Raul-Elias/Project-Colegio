package com.colegio.project.service;

import com.colegio.project.model.Docente;
import com.colegio.project.model.Horario;
import com.colegio.project.model.Seccion;
import com.colegio.project.repository.HorarioRepository;
import com.colegio.project.repository.DocenteRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class DocenteService {

    @Autowired
    private DocenteRepository docenteRepository;

    @Autowired
    private HorarioRepository horarioRepository;

    public Optional<Docente> buscarPorCorreo(String correo) {
        return docenteRepository.findByCorreo(correo);
    }

    // Horario propio del docente, ordenado por día y hora
    public List<Horario> horarioDe(Long docenteId) {
        return horarioRepository.findByDocente_Id(docenteId).stream()
                .sorted(Comparator.comparingInt((Horario h) -> Horario.DIAS.indexOf(h.getDiaSemana()))
                        .thenComparing(Horario::getHoraInicio))
                .toList();
    }

    // Secciones donde el docente dicta clases (sin repetir)
    public List<Seccion> seccionesDe(Long docenteId) {
        Map<Long, Seccion> unicas = new LinkedHashMap<>();
        for (Horario h : horarioDe(docenteId)) {
            unicas.putIfAbsent(h.getSeccion().getId(), h.getSeccion());
        }
        return List.copyOf(unicas.values());
    }

    // HU-16: un docente solo toma asistencia de las secciones donde dicta
    public boolean puedeTomarAsistencia(String correo, Long seccionId) {
        return buscarPorCorreo(correo)
                .map(d -> seccionesDe(d.getId()).stream().anyMatch(s -> s.getId().equals(seccionId)))
                .orElse(false);
    }

    public List<Docente> listarTodos() {
        return docenteRepository.findAll();
    }

    public Optional<Docente> buscarPorId(Long id) {
        return docenteRepository.findById(id);
    }

    public Docente guardar(Docente docente) {
        return docenteRepository.save(docente);
    }

    public void eliminar(Long id) {
        docenteRepository.deleteById(id);
    }

    public boolean dniEnUso(String dni, Long idActual) {
        return docenteRepository.findByDni(dni)
                .map(d -> !d.getId().equals(idActual))
                .orElse(false);
    }
}