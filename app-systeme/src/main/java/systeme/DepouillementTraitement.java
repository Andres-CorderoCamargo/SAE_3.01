package systeme;

import com.g3.vote.proto.PublierResultatRequest;
import com.g3.vote.proto.PublierResultatResponse;
import com.g3.vote.proto.RecupererAgregatRequest;
import com.g3.vote.proto.RecupererAgregatResponse;
import com.google.protobuf.ByteString;
import crypto.Chiffre;
import crypto.ClefPublique;

import java.sql.SQLException;
import java.util.List;

public class DepouillementTraitement {

    /** Ce que le serveur doit savoir d'un référendum pour le dépouiller. */
    public static class Dossier {
        public final String statut;
        public final String idScrutateur;
        public final String clePublique;

        public Dossier(String statut, String idScrutateur, String clePublique) {
            this.statut = statut;
            this.idScrutateur = idScrutateur;
            this.clePublique = clePublique;
        }
    }

    /** Accès à la base (remplacé par une fausse base dans les tests). */
    public interface Depot {
        /** null si le référendum n'existe pas ou n'a pas de clé. */
        Dossier lire(String idReferendum) throws SQLException;

        List<Chiffre> bulletins(String idReferendum) throws SQLException;

        /** Renvoie "OK" ou le motif du refus. */
        String publier(String idReferendum, String idScrutateur, long nbOui, long nbNon)
                throws SQLException;
    }

    private static final String REFUS = "Action réservée au scrutateur. Connectez-vous d'abord.";

    private final Depot depot;

    public DepouillementTraitement(Depot depot) {
        this.depot = depot;
    }

    /** @param idScrutateur tiré de la session, null si ce n'est pas un scrutateur */
    public RecupererAgregatResponse agregat(RecupererAgregatRequest requete, String idScrutateur) {
        if (idScrutateur == null) {
            return echec(REFUS);
        }
        String id = requete.getReferendumId().trim();
        if (id.isEmpty() || id.length() > 5) {
            return echec("Identifiant référendum invalide.");
        }
        try {
            Dossier dossier = depot.lire(id);
            if (dossier == null) {
                return echec("Référendum inconnu ou sans clé publique.");
            }
            if (!dossier.idScrutateur.equals(idScrutateur)) {
                return echec("Ce référendum est confié à un autre scrutateur.");
            }
            // Avant la clôture, un total partiel révélerait la tendance du vote
            if (!"CLOTURE".equals(dossier.statut)) {
                return echec("Le référendum doit être clôturé (et pas encore dépouillé).");
            }

            Urne urne = new Urne(ClefPublique.deserialiser(dossier.clePublique));
            List<Chiffre> bulletins = depot.bulletins(id);
            for (Chiffre bulletin : bulletins) {
                urne.ajouter(bulletin);
            }
            Chiffre total = urne.getTotal();

            return RecupererAgregatResponse.newBuilder()
                    .setSuccess(true)
                    .setMessage("Agrégat calculé.")
                    .setAgregatU(ByteString.copyFrom(total.octetsU()))
                    .setAgregatV(ByteString.copyFrom(total.octetsV()))
                    .setNbVotants(bulletins.size())
                    .build();

        } catch (SQLException e) {
            System.err.println("[SERVEUR] " + e.getMessage());
            return echec("Erreur base de données.");
        } catch (IllegalArgumentException e) {
            System.err.println("[SERVEUR] " + e.getMessage());
            return echec("Clé publique ou bulletin illisible.");
        }
    }

    public PublierResultatResponse publier(PublierResultatRequest requete, String idScrutateur) {
        String id = requete.getReferendumId().trim();
        String message;

        if (idScrutateur == null) {
            message = REFUS;
        } else if (id.isEmpty() || id.length() > 5) {
            message = "Identifiant référendum invalide.";
        } else {
            try {
                // La procédure vérifie le statut, le scrutateur et le total
                message = depot.publier(id, idScrutateur, requete.getNbOui(), requete.getNbNon());
            } catch (SQLException e) {
                System.err.println("[SERVEUR] " + e.getMessage());
                message = "Erreur base de données.";
            }
        }

        boolean succes = "OK".equals(message);
        return PublierResultatResponse.newBuilder()
                .setSuccess(succes)
                .setMessage(succes ? "Résultat publié." : message)
                .build();
    }

    private static RecupererAgregatResponse echec(String message) {
        return RecupererAgregatResponse.newBuilder()
                .setSuccess(false)
                .setMessage(message)
                .build();
    }
}