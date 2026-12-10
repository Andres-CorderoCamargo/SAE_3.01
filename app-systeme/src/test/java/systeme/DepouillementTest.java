package systeme;

import crypto.Chiffre;
import crypto.Chiffrement;
import crypto.ClefPrivee;
import crypto.ClefPublique;
import crypto.Dechiffrement;
import crypto.GenerationCles;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** [Agréger les bulletins à la clôture] Tests de Depouillement.totaliser (sans base). */
@DisplayName("[Agréger les bulletins à la clôture] Depouillement")
class DepouillementTest {

    private static final ClefPrivee SK = GenerationCles.genererCles();
    private static final ClefPublique PK = SK.clefPublique();

    /** Chiffre une liste de votes (1 = OUI, 0 = NON), comme le font les électeurs. */
    private static List<Chiffre> bulletins(int... votes) {
        List<Chiffre> liste = new ArrayList<>();
        for (int v : votes) {
            liste.add(Chiffrement.encrypt(BigInteger.valueOf(v), BigInteger.ONE, PK));
        }
        return liste;
    }

    private static BigInteger dechiffrer(Chiffre total, int nbBulletins) {
        return Dechiffrement.decrypt(total, BigInteger.valueOf(nbBulletins), SK);
    }

    @Test
    @DisplayName("5 bulletins (3 OUI, 2 NON) donnent un total qui se déchiffre en 3")
    void totalDesOui() {
        List<Chiffre> urne = bulletins(1, 0, 1, 1, 0);
        Chiffre total = Depouillement.totaliser(urne, PK);
        assertEquals(BigInteger.valueOf(3), dechiffrer(total, urne.size()));
    }

    @Test
    @DisplayName("aucun bulletin : le total se déchiffre en 0")
    void urneVide() {
        Chiffre total = Depouillement.totaliser(Collections.<Chiffre>emptyList(), PK);
        assertEquals(BigInteger.ZERO, dechiffrer(total, 0));
    }

    @Test
    @DisplayName("tous OUI et tous NON")
    void casLimites() {
        assertEquals(BigInteger.valueOf(20), dechiffrer(Depouillement.totaliser(bulletins(new int[] {
                1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1}), PK), 20));
        assertEquals(BigInteger.ZERO, dechiffrer(Depouillement.totaliser(bulletins(0, 0, 0, 0), PK), 4));
    }

    @Test
    @DisplayName("le résultat est UN SEUL chiffré, qui ne ressemble à aucun bulletin")
    void unSeulChiffre() {
        List<Chiffre> urne = bulletins(1, 0, 1);
        Chiffre total = Depouillement.totaliser(urne, PK);
        for (Chiffre b : urne) {
            assertNotEquals(b.u, total.u);
            assertNotEquals(b.v, total.v);
        }
    }

    @Test
    @DisplayName("l'ordre des bulletins ne change pas le total (relecture depuis la base)")
    void ordreSansImportance() {
        List<Chiffre> urne = bulletins(1, 1, 0, 1, 0, 0, 1);
        List<Chiffre> melangee = new ArrayList<>(urne);
        Collections.reverse(melangee);
        assertEquals(Depouillement.totaliser(urne, PK).u, Depouillement.totaliser(melangee, PK).u);
        assertEquals(Depouillement.totaliser(urne, PK).v, Depouillement.totaliser(melangee, PK).v);
    }

    @Test
    @DisplayName("un bulletin relu depuis la base (octets) donne le même total")
    void bulletinsRelusEnOctets() {
        List<Chiffre> urne = bulletins(1, 0, 1, 1);
        List<Chiffre> relus = new ArrayList<>();
        for (Chiffre b : urne) {
            relus.add(Chiffre.depuisOctets(b.octetsU(), b.octetsV()));   // comme DepouillementDAO
        }
        assertEquals(BigInteger.valueOf(3), dechiffrer(Depouillement.totaliser(relus, PK), relus.size()));
    }
}
