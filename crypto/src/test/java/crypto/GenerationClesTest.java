package crypto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.*;

/** [Générer ses clés] Tests de GenerationCles. */
@DisplayName("[Générer ses clés] GenerationCles")
class GenerationClesTest {

    private static final BigInteger UN = BigInteger.ONE;

    @Test
    @DisplayName("p fait 2048 bits et c'est un premier sûr : p et (p-1)/2 sont premiers")
    void pEstUnPremierSur() {
        BigInteger p = GenerationCles.P;
        assertEquals(2048, p.bitLength());
        assertTrue(p.isProbablePrime(64));
        assertTrue(p.subtract(UN).divide(BigInteger.valueOf(2)).isProbablePrime(64));
    }

    @Test
    @DisplayName("la clé générée est cohérente : h = g^x mod p")
    void cleCoherente() {
        ClefPrivee sk = GenerationCles.genererCles();
        ClefPublique pk = sk.clefPublique();
        assertEquals(GenerationCles.P, pk.p);
        assertEquals(GenerationCles.G, pk.g);
        assertEquals(pk.g.modPow(sk.x, pk.p), pk.h);
        assertTrue(sk.x.signum() > 0);
    }

    @Test
    @DisplayName("deux générations donnent deux clés privées différentes")
    void clesDifferentes() {
        assertNotEquals(GenerationCles.genererCles().x, GenerationCles.genererCles().x);
    }

    @Test
    @DisplayName("de bout en bout : chiffrer 6 votes, agréger, déchiffrer donne 4 OUI")
    void allerRetour() {
        ClefPrivee sk = GenerationCles.genererCles();
        ClefPublique pk = sk.clefPublique();
        Chiffre total = Agregation.neutre();
        for (int v : new int[] {1, 0, 1, 1, 0, 1}) {
            total = Agregation.agrege(total, Chiffrement.encrypt(BigInteger.valueOf(v), UN, pk), pk);
        }
        assertEquals(BigInteger.valueOf(4), Dechiffrement.decrypt(total, BigInteger.valueOf(6), sk));
    }

    @Test
    @DisplayName("la clé publique passe par serialiser / deserialiser sans changer")
    void serialisation() {
        ClefPublique pk = GenerationCles.genererCles().clefPublique();
        assertEquals(pk.h, ClefPublique.deserialiser(pk.serialiser()).h);
    }
}
