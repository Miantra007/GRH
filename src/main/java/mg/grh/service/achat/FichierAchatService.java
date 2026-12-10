package mg.grh.service.achat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Stockage des documents originaux du processus d'achat (devis, BL, factures, avoirs,
 * justificatifs de paiement, pièces de réclamation) sous uploads/achat/.
 * Le type réel est contrôlé à partir des premiers octets du fichier, pas de son extension.
 */
@Service
public class FichierAchatService {

    public static final long TAILLE_MAX = 10L * 1024 * 1024;
    private final Path racine;

    public FichierAchatService(@Value("${grh.achat.documents-dir:uploads/achat}") String racine) {
        this.racine = Path.of(racine).toAbsolutePath().normalize();
    }

    /** Enregistre un PDF obligatoire. */
    public String enregistrerPdf(MultipartFile fichier, String dossier, String libelle) {
        if (fichier == null || fichier.isEmpty()) throw new IllegalArgumentException("Joignez le PDF original : " + libelle + ".");
        return enregistrer(fichier, dossier, true, libelle);
    }

    /** Enregistre un PDF, JPEG, PNG ou MP4 facultatif ; renvoie null si aucun fichier n'est joint. */
    public String enregistrerFacultatif(MultipartFile fichier, String dossier, String libelle) {
        if (fichier == null || fichier.isEmpty()) return null;
        return enregistrer(fichier, dossier, false, libelle);
    }

    private String enregistrer(MultipartFile fichier, String dossier, boolean pdfSeulement, String libelle) {
        if (fichier.getSize() > TAILLE_MAX) throw new IllegalArgumentException(libelle + " : 10 Mo maximum.");
        try {
            byte[] o = fichier.getBytes();
            String extension = extension(o);
            if (extension == null || (pdfSeulement && !".pdf".equals(extension))) {
                throw new IllegalArgumentException(libelle + " : " + (pdfSeulement ? "un fichier PDF valide est attendu."
                        : "formats acceptés PDF, JPEG, PNG ou MP4."));
            }
            Path dir = racine.resolve(dossier).normalize();
            if (!dir.startsWith(racine)) throw new SecurityException("Chemin de stockage invalide.");
            Files.createDirectories(dir);
            Path cible = dir.resolve(UUID.randomUUID() + extension);
            Files.copy(fichier.getInputStream(), cible, StandardCopyOption.REPLACE_EXISTING);
            return racine.relativize(cible).toString().replace('\\', '/');
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible d'enregistrer le fichier joint.", e);
        }
    }

    /** Chemin absolu d'un document déjà enregistré (contrôle anti-traversée de répertoire). */
    public Path chemin(String relatif) {
        if (relatif == null || relatif.isBlank()) throw new IllegalStateException("Aucun document n'est associé.");
        Path p = racine.resolve(relatif).normalize();
        if (!p.startsWith(racine) || !Files.isRegularFile(p)) throw new IllegalStateException("Le document est introuvable.");
        return p;
    }

    public String typeMime(String relatif) {
        String r = relatif == null ? "" : relatif.toLowerCase();
        if (r.endsWith(".pdf")) return "application/pdf";
        if (r.endsWith(".png")) return "image/png";
        if (r.endsWith(".jpg")) return "image/jpeg";
        if (r.endsWith(".mp4")) return "video/mp4";
        return "application/octet-stream";
    }

    private static String extension(byte[] o) {
        if (o.length >= 5 && o[0] == '%' && o[1] == 'P' && o[2] == 'D' && o[3] == 'F' && o[4] == '-') return ".pdf";
        if (o.length >= 8 && (o[0] & 255) == 137 && o[1] == 80 && o[2] == 78 && o[3] == 71) return ".png";
        if (o.length >= 3 && (o[0] & 255) == 255 && (o[1] & 255) == 216 && (o[2] & 255) == 255) return ".jpg";
        if (o.length >= 8 && o[4] == 'f' && o[5] == 't' && o[6] == 'y' && o[7] == 'p') return ".mp4";
        return null;
    }
}
