package com.colegio.project.config;

import com.colegio.project.model.Usuario;
import com.colegio.project.repository.UsuarioRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * Seguridad en el servidor: ninguna ruta /api/** funciona sin sesión iniciada,
 * y cada rol solo puede usar las rutas que le corresponden.
 *
 *  ADMIN      -> todo
 *  DOCENTE    -> /api/docente/**  y  /api/asistencias/**  (solo sus secciones)
 *  ESTUDIANTE -> /api/agentes/tutor/**  (solo sus propios datos)
 */
@Component
public class SesionInterceptor implements HandlerInterceptor {

    // Nombre del dato guardado en la sesión HTTP
    public static final String CORREO = "sesionCorreo";
    // Datos que el interceptor deja en la petición para que los controladores sepan quién llama
    public static final String ATTR_CORREO = "usuarioCorreo";
    public static final String ATTR_ROL = "usuarioRol";

    @Autowired
    private UsuarioRepository usuarios;

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws IOException {
        String metodo = req.getMethod();
        if ("OPTIONS".equalsIgnoreCase(metodo)) return true;
        String ruta = req.getRequestURI();
        if (esPublica(ruta, metodo)) return true;

        HttpSession sesion = req.getSession(false);
        Object correo = sesion == null ? null : sesion.getAttribute(CORREO);
        if (correo == null) {
            return rechazar(res, 401, "Debes iniciar sesión");
        }
        Usuario u = usuarios.findByCorreo(correo.toString()).orElse(null);
        if (u == null) {
            sesion.invalidate();
            return rechazar(res, 401, "Debes iniciar sesión");
        }
        // HU-02, HU-03, HU-04: no se usa el sistema sin completar el primer ingreso
        if (Boolean.TRUE.equals(u.getPrimerIngreso()) || !Boolean.TRUE.equals(u.getTerminosAceptados())) {
            return rechazar(res, 403, "Primero cambia tu contraseña y acepta los términos y condiciones");
        }
        if ("ADMIN".equals(u.getRol()) && !Boolean.TRUE.equals(u.getDoblePasoActivo())) {
            return rechazar(res, 403, "Primero activa la verificación en dos pasos");
        }
        if (!rolPermitido(u.getRol(), ruta)) {
            return rechazar(res, 403, "No tienes permiso para esta acción");
        }
        req.setAttribute(ATTR_CORREO, u.getCorreo());
        req.setAttribute(ATTR_ROL, u.getRol());
        return true;
    }

    // Rutas que no piden sesión (el login, la encuesta de padres y el panel del director, que usa su propio token)
    private boolean esPublica(String ruta, String metodo) {
        if (ruta.startsWith("/api/auth/")) return true;
        if (ruta.equals("/api/encuestas") && "POST".equalsIgnoreCase(metodo)) return true;
        if (ruta.startsWith("/api/kpis")) return true;
        return ruta.startsWith("/api/agentes/") && !ruta.startsWith("/api/agentes/tutor");
    }

    private boolean rolPermitido(String rol, String ruta) {
        if (rol == null) return false;
        switch (rol) {
            case "ADMIN":
                return true;
            case "DOCENTE":
                return ruta.startsWith("/api/docente/") || ruta.startsWith("/api/asistencias");
            case "ESTUDIANTE":
                return ruta.startsWith("/api/agentes/tutor");
            default:
                return false;
        }
    }

    private boolean rechazar(HttpServletResponse res, int estado, String mensaje) throws IOException {
        res.setStatus(estado);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"mensaje\":\"" + mensaje + "\"}");
        return false;
    }
}
