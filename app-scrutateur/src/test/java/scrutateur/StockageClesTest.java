package scrutateur;

import crypto.ClefPrivee;
import crypto.ClefPublique;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** [Générer ses clés] Tests du stockage des clés sur l'appareil du scrutateur. */
@DisplayName("[Générer ses clés] StockageCles")
class StockageClesTest {

    private static final char[] PHRASE = "phrase de passe du scrutateur".toCharArray();

    private StockageCles nouveauStockage() throws IOException {
        Path dossier = Files.createTempDirectory("cles-test");
        dossier.toFile().deleteOnExit();
        return new StockageCles(dossier.resolve("cles"));
    }

    @Test
    @DisplayName("générer crée les deux fichiers, et la clé relue correspond à la clé publique")
    void genererPuisRelire() throws IOException {
        StockageCles s = nouveauStockage();
        ClefPublique pk = s.generer("R1", PHRASE);

        assertTrue(Files.exists(s.fichierClePrivee("R1")));
        assertTrue(Files.exists(s.fichierClePublique("R1")));
        assertEquals(2048, pk.p.bitLength());

        ClefPublique relue = s.clePublique("R1");
        assertEquals(pk.h, relue.h);

        ClefPrivee sk = s.clePrivee("R1", PHRASE);
        assertEquals(pk.h, sk.clefPublique().h);
    }

    @Test
    @DisplayName("le fichier de la clé privée ne contient pas x en clair")
    void clePriveeChiffree() throws IOException {
        StockageCles s = nouveauStockage();
        s.generer("R1", PHRASE);
        String contenu = new String(Files.readAllBytes(s.fichierClePrivee("R1")), StandardCharsets.US_ASCII);
        ClefPrivee sk = s.clePrivee("R1", PHRASE);
        assertTrue(contenu.startsWith("SAE-CLE-1:R1:"));
        assertFalse(contenu.contains(sk.x.toString()));
        assertFalse(contenu.contains(sk.x.toString(16)));
    }

    @Test
    @DisplayName("mauvaise phrase de passe : refus")
    void mauvaisePhrase() throws IOException {
        StockageCles s = nouveauStockage();
        s.generer("R1", PHRASE);
        assertThrows(IllegalArgumentException.class,
                () -> s.clePrivee("R1", "une autre phrase !!".toCharArray()));
    }

    @Test
    @DisplayName("une clé existante n'est jamais remplacée")
    void pasDEcrasement() throws IOException {
        StockageCles s = nouveauStockage();
        ClefPublique premiere = s.generer("R1", PHRASE);
        assertTrue(s.existe("R1"));
        assertThrows(FileAlreadyExistsException.class, () -> s.generer("R1", PHRASE));
        assertEquals(premiere.h, s.clePublique("R1").h);
    }

    @Test
    @DisplayName("deux référendums ont deux clés différentes")
    void deuxReferendums() throws IOException {
        StockageCles s = nouveauStockage();
        assertNotEquals(s.generer("R1", PHRASE).h, s.generer("R2", PHRASE).h);
    }

    @Test
    @DisplayName("identifiant invalide ou phrase trop courte : refus, aucun fichier créé")
    void entreesInvalides() throws IOException {
        StockageCles s = nouveauStockage();
        assertThrows(IllegalArgumentException.class, () -> s.generer("R/../1", PHRASE));
        assertThrows(IllegalArgumentException.class, () -> s.generer("TROPLONG", PHRASE));
        assertThrows(IllegalArgumentException.class, () -> s.generer("R1", "court".toCharArray()));
        assertFalse(s.existe("R1"));
    }

    @Test
    @DisplayName("identifiantValide : 1 à 5 caractères, lettres, chiffres, - et _")
    void identifiants() {
        assertTrue(StockageCles.identifiantValide("R1"));
        assertTrue(StockageCles.identifiantValide("REF_2"));
        assertFalse(StockageCles.identifiantValide(""));
        assertFalse(StockageCles.identifiantValide(null));
        assertFalse(StockageCles.identifiantValide("R1:2"));
        assertFalse(StockageCles.identifiantValide("../R1"));
    }
}
