package mg.grh.controller.achat;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.support.RequestContextUtils;

import java.net.URI;

/**
 * Erreurs métier du module achat : le message est affiché sur la page d'origine (flash « erreur »)
 * au lieu d'une page d'erreur technique.
 */
@ControllerAdvice(basePackages = "mg.grh.controller.achat")
public class AchatExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(AchatExceptionHandler.class);

    @ExceptionHandler(RuntimeException.class)
    public String gerer(RuntimeException e, HttpServletRequest req) {
        String message;
        if (e instanceof DataIntegrityViolationException) {
            LOG.warn("Contrainte de base violée sur {}", req.getRequestURI(), e);
            message = "Opération refusée par la base de données (doublon ou donnée incohérente).";
        } else if (e instanceof IllegalArgumentException || e instanceof IllegalStateException || e instanceof SecurityException
                || e instanceof mg.grh.exception.ResourceNotFoundException) {
            message = e.getMessage();
        } else {
            LOG.error("Erreur inattendue sur {}", req.getRequestURI(), e);
            message = "Erreur inattendue : " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
        RequestContextUtils.getOutputFlashMap(req).put("erreur", message);
        return "redirect:" + retour(req);
    }

    /** Page d'origine (Referer de la même application), sinon l'accueil achat. */
    private String retour(HttpServletRequest req) {
        String referer = req.getHeader("Referer");
        String courant = req.getRequestURI();
        try {
            if (referer != null) {
                URI uri = URI.create(referer);
                if (uri.getHost() == null || uri.getHost().equals(req.getServerName())) {
                    String chemin = uri.getRawPath() == null ? "" : uri.getRawPath();
                    if (!"GET".equals(req.getMethod()) || !chemin.equals(courant)) {
                        String ctx = req.getContextPath();
                        if (!ctx.isEmpty() && chemin.startsWith(ctx)) chemin = chemin.substring(ctx.length());
                        if (chemin.startsWith("/")) return chemin + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
                    }
                }
            }
        } catch (IllegalArgumentException ignored) {
            // Referer illisible : retour à l'accueil achat
        }
        return "/achat";
    }
}
