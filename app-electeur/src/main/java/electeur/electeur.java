package electeur;

import com.g3.vote.proto.PublicKeyResponse;
import com.g3.vote.proto.VoteResponse;
import crypto.Chiffre;

import java.io.IOException;
import java.net.Socket;
import client.reseaux.ClientTLS;
import com.g3.vote.ConfigTLS;

public class electeur {

    public static void main(String[] args) {
        String serveurHost = "127.0.0.1";
        int serveurPort = 8080;


        boolean tls = ConfigTLS.TLS_ACTIF;
        if (!tls) {
            System.out.println("[CLIENT] ATTENTION : TLS désactivé, "
                    + "le mot de passe circule en clair.");
        }

        System.out.println("[CLIENT] Connexion en cours vers le serveur de vote...");

        try (Socket socket = tls ? ClientTLS.connecter(serveurHost, serveurPort)
                : new Socket(serveurHost, serveurPort)) {
            System.out.println("[CLIENT] Connecté avec succès au serveur !");

            boolean continuer = true;

            while (continuer) {
                int choix = SaisieElecteur.afficherMenuEtChoisir();

                switch (choix) {
                    case 1:
                        // Inscription
                        SaisieElecteur.InfosInscription infos = SaisieElecteur.demanderInformationsInscription();
                        boolean reussi = ElecteurService.inscrireElecteur(
                                socket,
                                infos.getElecteurId(),
                                infos.getLogin(),
                                infos.getMdpClair(),
                                infos.getNom(),
                                infos.getPrenom()
                        );
                        if (reussi) {
                            System.out.println("[CLIENT] Inscription confirmée par le serveur.");
                        } else {
                            System.out.println("[CLIENT] Échec de l'inscription.");
                        }
                        break;

                    case 2:
                        // Connexion
                        SaisieElecteur.InfosConnexion identifiants =
                                SaisieElecteur.demanderInformationsConnexion();
                        String resultatConnexion = ElecteurService.seConnecter(
                                socket,
                                identifiants.getLogin(),
                                identifiants.getMotDePasse()
                        );
                        System.out.println("[CLIENT] " + resultatConnexion);
                        break;

                    case 3:
                        SaisieElecteur.InfosVote vote = SaisieElecteur.demanderInformationsVote();
                        if (vote.getVote() != 0 && vote.getVote() != 1) {
                            System.out.println("[CLIENT] Le vote doit être 0 ou 1.");
                            break;
                        }
                        PublicKeyResponse cle =
                                ElecteurService.demanderClePublique(socket, vote.getReferendumId());
                        if (!cle.getSuccess()) {
                            System.out.println("[CLIENT] " + cle.getMessage());
                            break;
                        }
                        Chiffre bulletin;
                        try {
                            bulletin = ChiffrementBulletin.chiffrer(vote.getVote(), cle.getPublicKey());
                        } catch (IllegalArgumentException e) {
                            System.out.println("[CLIENT] Vote annulé : " + e.getMessage());
                            break;
                        }
                        VoteResponse reponseVote = ElecteurService.voter(
                                socket,
                                vote.getElecteurId(),
                                vote.getReferendumId(),
                                bulletin.octetsU(),
                                bulletin.octetsV()
                        );
                        if (reponseVote.getSuccess()) {
                            System.out.println("[CLIENT] " + reponseVote.getMessage());
                        } else if (reponseVote.getIsLate()) {
                            System.out.println("[CLIENT] Trop tard : " + reponseVote.getMessage());
                        } else {
                            System.out.println("[CLIENT] Vote refusé : " + reponseVote.getMessage());
                        }
                        break;

                    case 4:
                        String idASupprimer = SaisieElecteur.demanderIdSuppression();
                        if (idASupprimer.isEmpty()) {
                            System.out.println("[CLIENT] Identifiant vide, suppression annulée.");
                        } else if (SaisieElecteur.demanderConfirmationSuppression(idASupprimer)) {
                            String resultat = ElecteurService.supprimerElecteur(socket, idASupprimer);
                            System.out.println("[CLIENT] " + resultat);
                        } else {
                            System.out.println("[CLIENT] Suppression annulée.");
                        }
                        break;

                    case 5:
                        SaisieElecteur.InfosModification modif = SaisieElecteur.demanderInformationsModification();
                        String resultatModif = ElecteurService.modifierElecteur(
                                socket,
                                modif.getElecteurId(),
                                modif.getLogin(),
                                modif.getNom(),
                                modif.getPrenom()
                        );
                        System.out.println("[CLIENT] " + resultatModif);
                        break;
                    case 6:
                        SaisieElecteur.InfosInscriptionReferendum inscr =
                                SaisieElecteur.demanderInformationsInscriptionReferendum();
                        String resultatInscr = ElecteurService.inscrireElecteurReferendum(
                                socket,
                                inscr.getIdReferendum(),
                                inscr.getIdElecteur()
                        );
                        System.out.println("[CLIENT] " + resultatInscr);
                        break;
                    case 7:
                        String idLancer = SaisieElecteur.demanderIdReferendum("LANCEMENT D'UN RÉFÉRENDUM");
                        System.out.println("[CLIENT] "
                                + ElecteurService.lancerReferendum(socket, idLancer));
                        break;

                    case 8:
                        String idCloturer = SaisieElecteur.demanderIdReferendum("CLÔTURE D'UN RÉFÉRENDUM");
                        System.out.println("[CLIENT] "
                                + ElecteurService.cloturerReferendum(socket, idCloturer));
                        break;

                    case 0:
                        System.out.println("Fermeture de la session électeur. Au revoir !");
                        continuer = false;
                        break;

                    default:
                        System.out.println("[ERREUR] Option invalide. Veuillez rechoisir.");
                        break;
                }
            }

        } catch (IOException e) {
            System.err.println("[CLIENT] Impossible de se connecter au serveur (est-il démarré ?) : " + e.getMessage());
        }
    }
}
