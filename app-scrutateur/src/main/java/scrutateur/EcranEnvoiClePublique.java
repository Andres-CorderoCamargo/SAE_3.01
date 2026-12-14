package scrutateur;

import crypto.ClefPublique;

import java.io.IOException;
import java.net.Socket;
import java.nio.file.NoSuchFileException;

/**
 * [Transfert de clés] Option 3 du menu scrutateur : relit la clé publique
 * générée par l'option 2 et la dépose auprès de l'urne.
 *
 * La clé privée ne quitte jamais l'appareil : seule la partie publique part.
 */

public class EcranEnvoiClePublique {

    private EcranEnvoiClePublique() {
    }

    public static void executer(Socket socket, StockageCles stockage) {
        if (ScrutateurService.getJetonSession().isEmpty()) {
            System.out.println("[SCRUTATEUR] Connectez-vous d'abord (option 1).");
            return;
        }

        String id = SaisieScrutateur.demanderIdReferendum("ENVOYER CLEFS PUB");
        if (!StockageCles.identifiantValide(id)) {
            System.out.println("[SCRUTATEUR] Identifiant invalide : 5 caractères maximum, lettres et chiffres.");
            return;
        }

        try {
            ClefPublique cle = stockage.clePublique(id);
            String serialisee = cle.serialiser();

            System.out.println("[SCRUTATEUR] Envoi de la clé publique de " + id + "...");
            String resultat = ScrutateurService.envoyerClePublique(socket, id, serialisee);
            System.out.println("[SCRUTATEUR] " + resultat);

        } catch (NoSuchFileException e) {
            System.out.println("[SCRUTATEUR] Aucune clé pour " + id + " : générez-la d'abord (option 2).");
        } catch (IOException e) {
            System.out.println("[SCRUTATEUR] Lecture impossible : " + e.getMessage());
        }
    }
}