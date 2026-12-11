package electeur;

import crypto.Chiffre;
import crypto.Chiffrement;
import crypto.ClefPublique;
import crypto.GenerationCles;

import java.math.BigInteger;

/** Chiffre le choix (0 ou 1) sur le poste de l'électeur. */
public final class ChiffrementBulletin {

    private ChiffrementBulletin() {
    }

    public static Chiffre chiffrer(int vote, String clePublique) {
        ClefPublique pk = ClefPublique.deserialiser(clePublique);
        if (!pk.p.equals(GenerationCles.P) || !pk.g.equals(GenerationCles.G)) {
            throw new IllegalArgumentException("Clé publique hors du groupe attendu");
        }
        return Chiffrement.encrypt(BigInteger.valueOf(vote), BigInteger.ONE, pk);
    }
}
