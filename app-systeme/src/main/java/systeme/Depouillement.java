package systeme;

import crypto.Agregation;
import crypto.Chiffre;
import crypto.ClefPublique;
import systeme.persistance.DepouillementDAO;

import java.sql.SQLException;
import java.util.List;

/**
 * [Agréger les bulletins à la clôture]
 *
 * À la clôture d'un référendum, on relit TOUS ses bulletins dans la table
 * Bulletins et on les multiplie entre eux (propriété homomorphe d'ElGamal) :
 * on obtient un seul chiffré, celui du total des OUI. Aucun bulletin n'est
 * jamais déchiffré.
 *
 * On relit tout à la clôture (plutôt que d'additionner à chaque vote) pour
 * qu'un redémarrage du serveur en cours de scrutin ne fasse rien perdre :
 * les bulletins sont en base, pas en mémoire.
 *
 * Le total est rangé dans la table TotauxChiffres, avec le nombre de
 * bulletins (c'est la borne B dont Dechiffrement.decrypt a besoin).
 */
public class Depouillement {

    private Depouillement() {
    }

    /**
     * Multiplie tous les bulletins entre eux. Sans bulletin, renvoie le
     * chiffré neutre, qui se déchiffre en 0.
     */
    public static Chiffre totaliser(List<Chiffre> bulletins, ClefPublique pk) {
        Chiffre total = Agregation.neutre();
        for (Chiffre bulletin : bulletins) {
            total = Agregation.agrege(total, bulletin, pk);
        }
        return total;
    }

    /**
     * Relit les bulletins du référendum, calcule le total chiffré et
     * l'enregistre. Appelé par le serveur juste après la clôture.
     *
     * @return le message à renvoyer à l'organisateur
     */
    public static String agregerALaCloture(String idReferendum) throws SQLException {
        ClefPublique pk = DepouillementDAO.lireClePublique(idReferendum);
        if (pk == null) {
            return "Aucune cle publique pour ce referendum : agregation impossible";
        }
        List<Chiffre> bulletins = DepouillementDAO.lireBulletins(idReferendum);
        Chiffre total = totaliser(bulletins, pk);
        DepouillementDAO.enregistrerTotal(idReferendum, total, bulletins.size());
        return "OK : " + bulletins.size() + " bulletin(s) agrege(s) en un seul total chiffre";
    }
}
