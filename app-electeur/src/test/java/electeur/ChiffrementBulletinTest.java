package electeur;

import crypto.Chiffre;
import crypto.GenerationCles;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotEquals;

class ChiffrementBulletinTest {

    @Test
    void leMemeChoixDonneDeuxChiffresDifferents() {
        String cle = GenerationCles.genererCles().clefPublique().serialiser();

        Chiffre a = ChiffrementBulletin.chiffrer(1, cle);
        Chiffre b = ChiffrementBulletin.chiffrer(1, cle);

        assertNotEquals(a.u, b.u);
        assertNotEquals(a.v, b.v);
    }
}
