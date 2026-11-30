package crypto;

import java.math.BigInteger;

/**
 * [Générer ses clés] KeyGen : crée la paire de clés ElGamal d'un référendum.
 *
 *   - p : un grand nombre premier (2048 bits), le même pour tous les scrutins ;
 *   - g : le générateur, toujours 4 ;
 *   - x : la clé PRIVÉE, tirée au hasard à chaque génération ;
 *   - h = g^x mod p : la clé PUBLIQUE.
 *
 * Pourquoi un p fixe ? Fabriquer un bon nombre premier de 2048 bits prend
 * plusieurs minutes, et ce n'est pas utile : le secret, c'est x, pas p.
 * On reprend donc un p standard (RFC 3526, groupe 14), publié et vérifié
 * par la communauté. Le test GenerationClesTest vérifie qu'il est premier.
 */
public final class GenerationCles {

    /** p du groupe 14 de la RFC 3526, écrit en hexadécimal. */
    public static final BigInteger P = new BigInteger(
            "FFFFFFFFFFFFFFFFC90FDAA22168C234C4C6628B80DC1CD1"
          + "29024E088A67CC74020BBEA63B139B22514A08798E3404DD"
          + "EF9519B3CD3A431B302B0A6DF25F14374FE1356D6D51C245"
          + "E485B576625E7EC6F44C42E9A637ED6B0BFF5CB6F406B7ED"
          + "EE386BFB5A899FA5AE9F24117C4B1FE649286651ECE45B3D"
          + "C2007CB8A163BF0598DA48361C55D39A69163FA8FD24CF5F"
          + "83655D23DCA3AD961C62F356208552BB9ED529077096966D"
          + "670C354E4ABC9804F1746C08CA18217C32905E462E36CE3B"
          + "E39E772C180E86039B2783A2EC07A28FB5C55DF06F4C52C9"
          + "DE2BCBF6955817183995497CEA956AE515D2261898FA0510"
          + "15728E5A8AACAA68FFFFFFFFFFFFFFFF", 16);

    /** Le générateur g = 4. */
    public static final BigInteger G = BigInteger.valueOf(4);

    private GenerationCles() {
    }

    /**
     * Génère une nouvelle paire de clés.
     * La clé publique s'obtient ensuite avec cle.clefPublique().
     */
    public static ClefPrivee genererCles() {
        // p' = (p - 1) / 2 ; x doit être entre 1 et p' - 1
        BigInteger pPrime = P.subtract(BigInteger.ONE).divide(BigInteger.valueOf(2));
        BigInteger x = Aleatoire.dans(pPrime.subtract(BigInteger.ONE)).add(BigInteger.ONE);
        return new ClefPrivee(P, G, x);
    }
}
