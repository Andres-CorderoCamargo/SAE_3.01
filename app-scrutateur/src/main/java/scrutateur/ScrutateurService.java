package scrutateur;

import com.g3.vote.proto.*;
import crypto.Chiffre;

import java.io.IOException;
import java.net.Socket;

/** Les echanges avec le serveur. Le scrutateur est une application
 *  independante : elle a son propre service, comme l'application electeur. */
public class ScrutateurService {

    private static String jetonSession = "";

    public static String getJetonSession() {
        return jetonSession;
    }

    public static String seConnecter(Socket socket, String login, String motDePasse) {
        try {
            LoginRequest request = LoginRequest.newBuilder()
                    .setLogin(login)
                    .setMotDePasse(motDePasse)
                    .build();

            ClientMessage clientMsg = ClientMessage.newBuilder()
                    .setLoginRequest(request)
                    .setLoginRequest(request)
                    .build();

            clientMsg.writeDelimitedTo(socket.getOutputStream());
            socket.getOutputStream().flush();

            LoginResponse response = LoginResponse.parseDelimitedFrom(socket.getInputStream());

            if (response == null) {
                return "Réponse vide du serveur";
            }
            if (!response.getSuccess()) {
                return response.getMessage();
            }

            if (!response.getRole().equals("SCRUTATEUR")) {
                return "Ce compte n'est pas un compte scrutateur (rôle " + response.getRole() + ")";
            }

            jetonSession = response.getJetonSession();
            return "Connecté en tant que SCRUTATEUR";

        } catch (IOException e) {
            System.err.println("Erreur réseau/flux : " + e.getMessage());
            return "Erreur réseau";
        }
    }
    public static String envoyerClePublique(Socket socket, String idReferendum,
                                            String clePublique) {
        try {
            AttribuerClePubliqueRequest request = AttribuerClePubliqueRequest.newBuilder()
                    .setReferendumId(idReferendum)
                    .setClePublique(clePublique)
                    .setJetonSession(jetonSession)
                    .build();

            ClientMessage clientMsg = ClientMessage.newBuilder()
                    .setAttribuerCleRequest(request)
                    .build();

            clientMsg.writeDelimitedTo(socket.getOutputStream());
            socket.getOutputStream().flush();

            AttribuerClePubliqueResponse response =
                    AttribuerClePubliqueResponse.parseDelimitedFrom(socket.getInputStream());

            if (response == null) {
                return "Réponse vide du serveur";
            }
            return response.getMessage();

        } catch (IOException e) {
            System.err.println("Erreur réseau/flux : " + e.getMessage());
            return "Erreur réseau";
        }
    }

    public static class Agregat {
        private final boolean succes;
        private final String message;
        private final Chiffre chiffre;
        private final long nbVotants;

        private Agregat(boolean succes, String message, Chiffre chiffre, long nbVotants) {
            this.succes = succes;
            this.message = message;
            this.chiffre = chiffre;
            this.nbVotants = nbVotants;
        }

        static Agregat echec(String message) {
            return new Agregat(false, message, null, 0);
        }

        public boolean isSucces() { return succes; }
        public String getMessage() { return message; }
        public Chiffre getChiffre() { return chiffre; }
        public long getNbVotants() { return nbVotants; }
    }

    public static Agregat recupererAgregat(Socket socket, String idReferendum) {
        try {
            RecupererAgregatRequest request = RecupererAgregatRequest.newBuilder()
                    .setReferendumId(idReferendum)
                    .setJetonSession(jetonSession)
                    .build();

            ClientMessage clientMsg = ClientMessage.newBuilder()
                    .setRecupererAgregatRequest(request)
                    .build();

            clientMsg.writeDelimitedTo(socket.getOutputStream());
            socket.getOutputStream().flush();

            RecupererAgregatResponse response =
                    RecupererAgregatResponse.parseDelimitedFrom(socket.getInputStream());

            if (response == null) {
                return Agregat.echec("Réponse vide du serveur");
            }
            if (!response.getSuccess()) {
                return Agregat.echec(response.getMessage());
            }
            Chiffre chiffre = Chiffre.depuisOctets(
                    response.getAgregatU().toByteArray(),
                    response.getAgregatV().toByteArray());
            return new Agregat(true, response.getMessage(), chiffre, response.getNbVotants());

        } catch (IOException e) {
            System.err.println("Erreur réseau/flux : " + e.getMessage());
            return Agregat.echec("Erreur réseau");
        }
    }

    /** Envoie le résultat déchiffré ; le serveur le vérifie puis le publie. */
    public static String publierResultat(Socket socket, String idReferendum,
                                         long nbOui, long nbNon) {
        try {
            PublierResultatRequest request = PublierResultatRequest.newBuilder()
                    .setReferendumId(idReferendum)
                    .setNbOui(nbOui)
                    .setNbNon(nbNon)
                    .setJetonSession(jetonSession)
                    .build();

            ClientMessage clientMsg = ClientMessage.newBuilder()
                    .setPublierResultatRequest(request)
                    .build();

            clientMsg.writeDelimitedTo(socket.getOutputStream());
            socket.getOutputStream().flush();

            PublierResultatResponse response =
                    PublierResultatResponse.parseDelimitedFrom(socket.getInputStream());

            if (response == null) {
                return "Réponse vide du serveur";
            }
            return response.getMessage();

        } catch (IOException e) {
            System.err.println("Erreur réseau/flux : " + e.getMessage());
            return "Erreur réseau";
        }
    }


}
