package crypto;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * [Générer ses clés] Chiffre la clé privée x avec une phrase de passe, pour
 * pouvoir la ranger sur l'appareil du scrutateur (demande du client).
 *
 * Même idée que le hachage du TD8 :
 *   1. PBKDF2 transforme la phrase de passe en une clé AES de 256 bits.
 *      Comme bcrypt, il utilise un sel aléatoire et il est volontairement
 *      lent (600 000 tours) pour qu'on ne puisse pas deviner la phrase.
 *   2. AES-GCM chiffre x avec cette clé. GCM vérifie aussi que le résultat
 *      est intact : une mauvaise phrase ou un fichier modifié est refusé.
 *
 * Le fichier fait une ligne :  SAE-CLE-1:idReferendum:sel:iv:xChiffre
 * (sel, iv et xChiffre en Base64). Il n'y a que x à chiffrer : p et g sont
 * les mêmes pour tous les scrutins (voir GenerationCles).
 *
 * Si la phrase de passe est perdue, x l'est aussi : le total du référendum
 * ne peut plus être déchiffré.
 */
public final class CoffreClePrivee {

    /** Longueur minimale de la phrase de passe. */
    public static final int LONGUEUR_MIN = 12;

    private static final String ENTETE = "SAE-CLE-1";
    private static final int TOURS = 600_000;
    private static final SecureRandom RND = new SecureRandom();

    private CoffreClePrivee() {
    }

    /** Chiffre la clé privée : renvoie le texte à écrire dans le fichier. */
    public static String verrouiller(ClefPrivee cle, String idReferendum, char[] phrase) {
        if (phrase.length < LONGUEUR_MIN) {
            throw new IllegalArgumentException("Phrase de passe trop courte (" + LONGUEUR_MIN + " caracteres minimum)");
        }
        byte[] sel = aleatoire(16);
        byte[] iv = aleatoire(12);
        byte[] x = cle.x.toByteArray();

        byte[] xChiffre = aes(Cipher.ENCRYPT_MODE, phrase, sel, iv, idReferendum, x);

        Base64.Encoder b64 = Base64.getEncoder();
        return ENTETE + ":" + idReferendum + ":" + b64.encodeToString(sel)
                + ":" + b64.encodeToString(iv) + ":" + b64.encodeToString(xChiffre);
    }

    /**
     * Déchiffre la clé privée.
     *
     * @throws IllegalArgumentException mauvaise phrase de passe, fichier
     *         modifié ou abîmé, ou fichier d'un autre référendum
     */
    public static ClefPrivee deverrouiller(String contenu, String idReferendum, char[] phrase) {
        String[] morceaux = contenu.trim().split(":");
        if (morceaux.length != 5 || !morceaux[0].equals(ENTETE)) {
            throw new IllegalArgumentException("Fichier de cle invalide");
        }
        if (!morceaux[1].equals(idReferendum)) {
            throw new IllegalArgumentException("Ce fichier est la cle du referendum " + morceaux[1]);
        }
        Base64.Decoder b64 = Base64.getDecoder();
        byte[] sel = b64.decode(morceaux[2]);
        byte[] iv = b64.decode(morceaux[3]);
        byte[] xChiffre = b64.decode(morceaux[4]);

        byte[] x = aes(Cipher.DECRYPT_MODE, phrase, sel, iv, idReferendum, xChiffre);
        return new ClefPrivee(GenerationCles.P, GenerationCles.G, new BigInteger(x));
    }

    /**
     * Chiffre ou déchiffre avec AES-GCM, la clé AES venant de la phrase de passe.
     * L'identifiant du référendum est « collé » au chiffré (updateAAD) : le
     * fichier de R1 ne se déchiffre pas en se faisant passer pour R2.
     */
    private static byte[] aes(int mode, char[] phrase, byte[] sel, byte[] iv,
                              String idReferendum, byte[] donnees) {
        try {
            // 1. phrase de passe -> clé AES de 256 bits (PBKDF2)
            PBEKeySpec spec = new PBEKeySpec(phrase, sel, TOURS, 256);
            byte[] cleAes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();

            // 2. AES-GCM (128 = taille du code de vérification, en bits)
            Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
            aes.init(mode, new SecretKeySpec(cleAes, "AES"), new GCMParameterSpec(128, iv));
            aes.updateAAD(idReferendum.getBytes(StandardCharsets.UTF_8));
            return aes.doFinal(donnees);

        } catch (GeneralSecurityException | IllegalArgumentException e) {
            // En déchiffrement, GCM échoue si la phrase est fausse ou le fichier modifié.
            throw new IllegalArgumentException("Phrase de passe incorrecte ou fichier modifie", e);
        }
    }

    private static byte[] aleatoire(int taille) {
        byte[] octets = new byte[taille];
        RND.nextBytes(octets);
        return octets;
    }
}
