package scrutateur;

import crypto.ClefPrivee;
import crypto.ClefPublique;
import crypto.CoffreClePrivee;
import crypto.GenerationCles;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * [Générer ses clés] Range les clés du scrutateur sur son appareil.
 *
 * Pour chaque référendum, deux fichiers dans ~/.sae-scrutateur/cles/ :
 *   - R1.cle : la clé privée, CHIFFRÉE avec la phrase de passe ;
 *   - R1.pub : la clé publique (p:g:h), en clair puisqu'elle est publique.
 *     L'option 3 (« Transfert de clés ») la relit pour l'envoyer au serveur.
 *
 * Une clé n'est jamais remplacée : la perdre rendrait le total du
 * référendum impossible à déchiffrer.
 */
public class StockageCles {

    private final Path dossier;

    /** Dossier normal : ~/.sae-scrutateur/cles/ */
    public StockageCles() {
        this(Paths.get(System.getProperty("user.home"), ".sae-scrutateur", "cles"));
    }

    /** Avec un autre dossier (pour les tests). */
    public StockageCles(Path dossier) {
        this.dossier = dossier;
    }

    /** Comme en base : 1 à 5 lettres, chiffres, - ou _ (pas de « / » ni de « : »). */
    public static boolean identifiantValide(String id) {
        return id != null && id.matches("[A-Za-z0-9_-]{1,5}");
    }

    public Path fichierClePrivee(String id) {
        return dossier.resolve(id + ".cle");
    }

    public Path fichierClePublique(String id) {
        return dossier.resolve(id + ".pub");
    }

    public boolean existe(String id) {
        return Files.exists(fichierClePrivee(id)) || Files.exists(fichierClePublique(id));
    }

    /**
     * Génère la paire de clés, puis enregistre la clé privée chiffrée et la
     * clé publique.
     *
     * @return la clé publique
     * @throws FileAlreadyExistsException si une clé existe déjà pour ce référendum
     */
    public ClefPublique generer(String id, char[] phrase) throws IOException {
        if (!identifiantValide(id)) {
            throw new IllegalArgumentException("Identifiant de referendum invalide");
        }
        if (existe(id)) {
            throw new FileAlreadyExistsException(fichierClePrivee(id).toString());
        }
        ClefPrivee cle = GenerationCles.genererCles();
        String coffre = CoffreClePrivee.verrouiller(cle, id, phrase);   // vérifie aussi la phrase
        ClefPublique publique = cle.clefPublique();

        Files.createDirectories(dossier);
        ecrire(fichierClePrivee(id), coffre);
        ecrire(fichierClePublique(id), publique.serialiser());
        // La clé privée n'est lisible que par son propriétaire (quand le système le permet).
        fichierClePrivee(id).toFile().setReadable(false, false);
        fichierClePrivee(id).toFile().setReadable(true, true);
        return publique;
    }

    /** Relit la clé publique (pas besoin de la phrase de passe). */
    public ClefPublique clePublique(String id) throws IOException {
        return ClefPublique.deserialiser(lire(fichierClePublique(id)));
    }

    /** Relit la clé privée, pour déchiffrer le total. */
    public ClefPrivee clePrivee(String id, char[] phrase) throws IOException {
        return CoffreClePrivee.deverrouiller(lire(fichierClePrivee(id)), id, phrase);
    }

    private static void ecrire(Path fichier, String texte) throws IOException {
        Files.write(fichier, texte.getBytes(StandardCharsets.UTF_8));
    }

    private static String lire(Path fichier) throws IOException {
        return new String(Files.readAllBytes(fichier), StandardCharsets.UTF_8).trim();
    }
}
