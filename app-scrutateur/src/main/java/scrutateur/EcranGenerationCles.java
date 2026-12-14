package scrutateur;

import crypto.CoffreClePrivee;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.util.Arrays;

/**
 * [Générer ses clés] Option 2 du menu scrutateur : génère la paire de clés
 * d'un référendum et range la clé privée, chiffrée, sur l'appareil.
 *
 * Réservé à un scrutateur connecté. L'envoi de la clé publique au serveur
 * relève de l'option 3 (carte « Transfert de clés ») : elle la relit avec
 * StockageCles.clePublique(id).
 */
public class EcranGenerationCles {

    private EcranGenerationCles() {
    }

    public static void executer(StockageCles stockage) {
        if (ScrutateurService.getJetonSession().isEmpty()) {
            System.out.println("[SCRUTATEUR] Connectez-vous d'abord (option 1).");
            return;
        }

        String id = SaisieScrutateur.demanderIdReferendum();
        if (!StockageCles.identifiantValide(id)) {
            System.out.println("[SCRUTATEUR] Identifiant invalide : 5 caractères maximum, lettres et chiffres.");
            return;
        }
        if (stockage.existe(id)) {
            System.out.println("[SCRUTATEUR] Une clé existe déjà pour " + id + " : elle n'est pas remplacée.");
            return;
        }

        System.out.println("Choisissez une phrase de passe (" + CoffreClePrivee.LONGUEUR_MIN
                + " caractères minimum). Elle chiffre votre clé privée sur cet appareil.");
        System.out.println("ATTENTION : sans elle, le résultat de ce référendum ne pourra pas être déchiffré.");
        char[] phrase = SaisieScrutateur.demanderSecret("Phrase de passe : ");
        char[] confirmation = SaisieScrutateur.demanderSecret("Confirmez la phrase de passe : ");
        try {
            if (!Arrays.equals(phrase, confirmation)) {
                System.out.println("[SCRUTATEUR] Les deux phrases ne correspondent pas.");
                return;
            }
            if (phrase.length < CoffreClePrivee.LONGUEUR_MIN) {
                System.out.println("[SCRUTATEUR] Phrase trop courte.");
                return;
            }

            System.out.println("[SCRUTATEUR] Génération de la paire de clés (2048 bits)...");
            stockage.generer(id, phrase);
            System.out.println("[SCRUTATEUR] Clés du référendum " + id + " générées.");
            System.out.println("[SCRUTATEUR] Clé privée (chiffrée) : " + stockage.fichierClePrivee(id));
            System.out.println("[SCRUTATEUR] Clé publique          : " + stockage.fichierClePublique(id));

        } catch (FileAlreadyExistsException e) {
            System.out.println("[SCRUTATEUR] Une clé existe déjà pour " + id + " : elle n'est pas remplacée.");
        } catch (IOException e) {
            System.out.println("[SCRUTATEUR] Enregistrement impossible : " + e.getMessage());
        } finally {
            Arrays.fill(phrase, '\0');
            Arrays.fill(confirmation, '\0');
        }
    }
}
