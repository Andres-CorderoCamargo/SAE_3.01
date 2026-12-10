package systeme.persistance;

import crypto.Chiffre;
import crypto.ClefPublique;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * [Agréger les bulletins à la clôture] Accès à la base pour le dépouillement :
 * lire la clé publique et les bulletins d'un référendum, enregistrer le total.
 */
public class DepouillementDAO {

    private DepouillementDAO() {
    }

    /** La clé publique du référendum, ou null s'il n'en a pas. */
    public static ClefPublique lireClePublique(String idReferendum) throws SQLException {
        try (Connection cx = BaseDeDonnees.ouvrir();
             PreparedStatement req = cx.prepareStatement(
                     "SELECT clePublique FROM ClesReferendum WHERE idReferendum = ?")) {
            req.setString(1, idReferendum);
            try (ResultSet rs = req.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return ClefPublique.deserialiser(rs.getString(1));
            }
        }
    }

    /** Tous les bulletins chiffrés déposés pour ce référendum. */
    public static List<Chiffre> lireBulletins(String idReferendum) throws SQLException {
        List<Chiffre> bulletins = new ArrayList<>();
        try (Connection cx = BaseDeDonnees.ouvrir();
             PreparedStatement req = cx.prepareStatement(
                     "SELECT bulletinU, bulletinV FROM Bulletins WHERE idReferendum = ?")) {
            req.setString(1, idReferendum);
            try (ResultSet rs = req.executeQuery()) {
                while (rs.next()) {
                    bulletins.add(Chiffre.depuisOctets(rs.getBytes(1), rs.getBytes(2)));
                }
            }
        }
        return bulletins;
    }

    /**
     * Enregistre le total chiffré du référendum. Si un total existait déjà,
     * il est remplacé : on peut donc relancer le calcul sans risque.
     */
    public static void enregistrerTotal(String idReferendum, Chiffre total, int nbBulletins)
            throws SQLException {
        try (Connection cx = BaseDeDonnees.ouvrir()) {
            cx.setAutoCommit(false);
            try (PreparedStatement supprimer = cx.prepareStatement(
                         "DELETE FROM TotauxChiffres WHERE idReferendum = ?");
                 PreparedStatement inserer = cx.prepareStatement(
                         "INSERT INTO TotauxChiffres (idReferendum, totalU, totalV, nbBulletins) "
                       + "VALUES (?, ?, ?, ?)")) {
                supprimer.setString(1, idReferendum);
                supprimer.executeUpdate();

                inserer.setString(1, idReferendum);
                inserer.setBytes(2, total.octetsU());
                inserer.setBytes(3, total.octetsV());
                inserer.setInt(4, nbBulletins);
                inserer.executeUpdate();

                cx.commit();
            } catch (SQLException e) {
                cx.rollback();
                throw e;
            }
        }
    }
}
