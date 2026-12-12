package systeme.persistance;

import crypto.Chiffre;
import systeme.DepouillementTraitement;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class DepouillementDAO implements DepouillementTraitement.Depot {

    @Override
    public DepouillementTraitement.Dossier lire(String idReferendum) throws SQLException {
        String sql = "SELECT r.statutReferendum, c.idScrutateur, c.clePublique "
                + "FROM Referendums r JOIN ClesReferendum c ON c.idReferendum = r.idReferendum "
                + "WHERE r.idReferendum = ?";
        try (Connection cx = BaseDeDonnees.ouvrir();
             PreparedStatement req = cx.prepareStatement(sql)) {
            req.setString(1, idReferendum);
            try (ResultSet rs = req.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new DepouillementTraitement.Dossier(
                        rs.getString(1), rs.getString(2), rs.getString(3));
            }
        }
    }

    @Override
    public List<Chiffre> bulletins(String idReferendum) throws SQLException {
        String sql = "SELECT bulletinU, bulletinV FROM Bulletins WHERE idReferendum = ?";
        try (Connection cx = BaseDeDonnees.ouvrir();
             PreparedStatement req = cx.prepareStatement(sql)) {
            req.setString(1, idReferendum);
            try (ResultSet rs = req.executeQuery()) {
                List<Chiffre> bulletins = new ArrayList<>();
                while (rs.next()) {
                    bulletins.add(Chiffre.depuisOctets(rs.getBytes(1), rs.getBytes(2)));
                }
                return bulletins;
            }
        }
    }

    @Override
    public String publier(String idReferendum, String idScrutateur, long nbOui, long nbNon)
            throws SQLException {
        try (Connection cx = BaseDeDonnees.ouvrir();
             CallableStatement proc = cx.prepareCall("{ call publierResultat(?, ?, ?, ?, ?) }")) {
            proc.setString(1, idReferendum);
            proc.setString(2, idScrutateur);
            proc.setLong(3, nbOui);
            proc.setLong(4, nbNon);
            proc.registerOutParameter(5, Types.VARCHAR);
            proc.execute();
            return proc.getString(5);
        }
    }
}