package electeur.ihm;

import com.g3.vote.proto.PublicKeyResponse;
import com.g3.vote.proto.VoteResponse;
import crypto.Chiffre;
import electeur.ChiffrementBulletin;
import electeur.ElecteurService;
import client.reseaux.ClientTLS;
import com.g3.vote.ConfigTLS;

import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.io.IOException;
import java.net.Socket;

public class ControleurFenetre {

    private static final String HOTE = "127.0.0.1";
    private static final int PORT = 8080;

    @FXML
    private TextField txtLogin, txtReferendum;

    @FXML
    private PasswordField txtMotDePasse;

    @FXML
    private ComboBox<String> cbChoix;

    @FXML
    private Label labServeur, labEtat;

    // La meme socket pour toute la session, comme dans l'application console.
    private Socket socket;

    /** Appelee automatiquement par JavaFX apres le chargement du FXML. */
    public void initialize() {
        cbChoix.getItems().add("Oui");
        cbChoix.getItems().add("Non");

        try {
            socket = ConfigTLS.TLS_ACTIF
                    ? ClientTLS.connecter(HOTE, PORT)
                    : new Socket(HOTE, PORT);
            labServeur.setText("Serveur : connecte a " + HOTE + ":" + PORT);
        } catch (IOException e) {
            labServeur.setText("Serveur : injoignable (est-il demarre ?)");
            afficher(Alert.AlertType.ERROR, "Impossible de joindre l'urne sur "
                    + HOTE + ":" + PORT + ".\nLancez le serveur, puis relancez cette fenetre.");
        }
    }

    /** Appelee quand l'utilisateur ferme la fenetre. */
    public void fermetureFenetre() {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException e) {
                System.err.println("Fermeture de la socket : " + e.getMessage());
            }
        }
    }

    @FXML
    private void btConnecterClicked() {
        if (socket == null) {
            afficher(Alert.AlertType.ERROR, "Pas de connexion au serveur.");
            return;
        }
        String login = txtLogin.getText().trim();
        String motDePasse = txtMotDePasse.getText();
        if (login.isEmpty() || motDePasse.isEmpty()) {
            afficher(Alert.AlertType.WARNING, "Remplissez le login et le mot de passe.");
            return;
        }

        String resultat = ElecteurService.seConnecter(socket, login, motDePasse);
        labEtat.setText(resultat);

        if (ElecteurService.getJetonSession().isEmpty()) {
            afficher(Alert.AlertType.ERROR, resultat);
        } else {
            afficher(Alert.AlertType.INFORMATION, resultat);
        }
    }

    @FXML
    private void btVoterClicked() {
        if (socket == null) {
            afficher(Alert.AlertType.ERROR, "Pas de connexion au serveur.");
            return;
        }
        if (ElecteurService.getJetonSession().isEmpty()) {
            afficher(Alert.AlertType.WARNING, "Connectez-vous d'abord.");
            return;
        }

        String referendum = txtReferendum.getText().trim();
        String choix = cbChoix.getValue();
        if (referendum.isEmpty() || choix == null) {
            afficher(Alert.AlertType.WARNING,
                    "Indiquez le referendum et votre choix.");
            return;
        }
        int vote = choix.equals("Oui") ? 1 : 0;

        try {
            // 1. On demande la cle publique du referendum au serveur.
            PublicKeyResponse cle = ElecteurService.demanderClePublique(socket, referendum);
            if (!cle.getSuccess()) {
                labEtat.setText(cle.getMessage());
                afficher(Alert.AlertType.ERROR, cle.getMessage());
                return;
            }

            // 2. On chiffre le bulletin ICI, sur le poste de l'electeur.
            Chiffre bulletin = ChiffrementBulletin.chiffrer(vote, cle.getPublicKey());

            // 3. On envoie seulement le chiffre : le serveur ne sait pas pour quoi on a vote.
            VoteResponse reponse = ElecteurService.voter(socket, txtLogin.getText().trim(),
                    referendum, bulletin.octetsU(), bulletin.octetsV());

            labEtat.setText(reponse.getMessage());
            if (reponse.getSuccess()) {
                afficher(Alert.AlertType.INFORMATION, reponse.getMessage());
                cbChoix.setValue(null);
            } else {
                afficher(Alert.AlertType.ERROR, reponse.getMessage());
            }

        } catch (IllegalArgumentException e) {
            labEtat.setText("Vote annule : " + e.getMessage());
            afficher(Alert.AlertType.ERROR, "Vote annule : " + e.getMessage());
        } catch (IOException e) {
            labEtat.setText("Erreur reseau : " + e.getMessage());
            afficher(Alert.AlertType.ERROR, "Erreur reseau : " + e.getMessage());
        }
    }

    private void afficher(Alert.AlertType type, String message) {
        Alert alert = new Alert(type);
        alert.setTitle("Vote electronique");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
