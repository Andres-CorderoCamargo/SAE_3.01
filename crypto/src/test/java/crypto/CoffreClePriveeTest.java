package crypto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** [Générer ses clés] Tests du chiffrement de la clé privée. */
@DisplayName("[Générer ses clés] CoffreClePrivee")
class CoffreClePriveeTest {

    private static final ClefPrivee SK = GenerationCles.genererCles();
    private static final char[] PHRASE = "phrase de passe du scrutateur".toCharArray();
    private static final String COFFRE = CoffreClePrivee.verrouiller(SK, "R1", PHRASE);

    @Test
    @DisplayName("verrouiller puis déverrouiller redonne la même clé")
    void allerRetour() {
        assertEquals(SK.x, CoffreClePrivee.deverrouiller(COFFRE, "R1", PHRASE).x);
    }

    @Test
    @DisplayName("le fichier commence par SAE-CLE-1:R1 et ne contient pas x en clair")
    void xNonLisible() {
        assertTrue(COFFRE.startsWith("SAE-CLE-1:R1:"));
        assertFalse(COFFRE.contains(SK.x.toString()));
        assertFalse(COFFRE.contains(SK.x.toString(16)));
    }

    @Test
    @DisplayName("deux verrouillages de la même clé donnent deux textes différents (sel aléatoire)")
    void selAleatoire() {
        assertNotEquals(COFFRE, CoffreClePrivee.verrouiller(SK, "R1", PHRASE));
    }

    @Test
    @DisplayName("mauvaise phrase de passe : refus")
    void mauvaisePhrase() {
        assertThrows(IllegalArgumentException.class,
                () -> CoffreClePrivee.deverrouiller(COFFRE, "R1", "une autre phrase !!".toCharArray()));
    }

    @Test
    @DisplayName("fichier modifié : refus")
    void fichierModifie() {
        String abime = COFFRE.substring(0, COFFRE.length() - 2) + (COFFRE.endsWith("AA") ? "BB" : "AA");
        assertThrows(IllegalArgumentException.class, () -> CoffreClePrivee.deverrouiller(abime, "R1", PHRASE));
    }

    @Test
    @DisplayName("fichier d'un autre référendum : refus, même en changeant R1 en R2 dans le texte")
    void autreReferendum() {
        assertThrows(IllegalArgumentException.class, () -> CoffreClePrivee.deverrouiller(COFFRE, "R2", PHRASE));
        String trafique = COFFRE.replaceFirst(":R1:", ":R2:");
        assertThrows(IllegalArgumentException.class, () -> CoffreClePrivee.deverrouiller(trafique, "R2", PHRASE));
    }

    @Test
    @DisplayName("phrase trop courte : refus")
    void phraseTropCourte() {
        assertThrows(IllegalArgumentException.class,
                () -> CoffreClePrivee.verrouiller(SK, "R1", "court".toCharArray()));
    }

    @Test
    @DisplayName("fichier au mauvais format : refus")
    void formatInvalide() {
        assertThrows(IllegalArgumentException.class, () -> CoffreClePrivee.deverrouiller("n'importe quoi", "R1", PHRASE));
        assertThrows(IllegalArgumentException.class,
                () -> CoffreClePrivee.deverrouiller("SAE-CLE-1:R1:%%:%%:%%", "R1", PHRASE));
    }
}
