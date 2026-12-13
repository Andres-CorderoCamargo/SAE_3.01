package scrutateur;

import crypto.ClefPrivee;
import crypto.Dechiffrement;

import java.io.IOException;
import java.math.BigInteger;
import java.net.Socket;
import java.nio.file.Files;
import java.util.Arrays;

/**
 * [Déchiffrer et publier] Option 4 du menu scrutateur.
 *
 *   1. demande à l'urne l'AGRÉGAT des bulletins du référendum (produit de
 *      tous les chiffrés, calculé par le serveur avec Agregation.agrege)
 *      et le nombre de votants ;
 *   2. déverrouille la clé privée avec la phrase de passe (option 2) ;
 *   3. déchiffre l'agrégat avec Dechiffrement.decrypt : on obtient le
 *      nombre de Oui, sans jamais déchiffrer un bulletin individuel ;
 *   4. après confirmation, envoie le résultat (Oui / Non) au serveur,
 *      qui le publie.
 *
 * La clé privée ne quitte jamais l'appareil : seul le résultat en clair part.
 */
public class EcranPublicationResultat {

    private EcranPublicationResultat() {
    }

    public static void executer(Socket socket, StockageCles stockage) {
        if (ScrutateurService.getJetonSession().isEmpty()) {
            System.out.println("[SCRUTATEUR] Connectez-vous d'abord (option 1).");
            return;
        }

        String id = SaisieScrutateur.demanderIdReferendum("DÉCHIFFRER ET PUBLIER LE RÉSULTAT");
        if (!StockageCles.identifiantValide(id)) {
            System.out.println("[SCRUTATEUR] Identifiant invalide : 5 caractères maximum, lettres et chiffres.");
            return;
        }
        if (!Files.exists(stockage.fichierClePrivee(id))) {
            System.out.println("[SCRUTATEUR] Aucune clé privée pour " + id
                    + " sur cet appareil : impossible de déchiffrer.");
            return;
        }

        // 1. L'agrégat des bulletins (le serveur refuse si le vote n'est pas clos)
        System.out.println("[SCRUTATEUR] Récupération des bulletins agrégés de " + id + "...");
        ScrutateurService.Agregat agregat = ScrutateurService.recupererAgregat(socket, id);
        if (!agregat.isSucces()) {
            System.out.println("[SCRUTATEUR] " + agregat.getMessage());
            return;
        }
        long nbVotants = agregat.getNbVotants();
        System.out.println("[SCRUTATEUR] " + nbVotants + " bulletin(s) reçu(s).");

        // 2. La clé privée, déverrouillée avec la phrase de passe
        char[] phrase = SaisieScrutateur.demanderSecret("Phrase de passe de la clé de " + id + " : ");
        ClefPrivee sk;
        try {
            sk = stockage.clePrivee(id, phrase);
        } catch (IllegalArgumentException e) {
            // mauvaise phrase, fichier modifié ou clé d'un autre référendum
            System.out.println("[SCRUTATEUR] " + e.getMessage());
            return;
        } catch (IOException e) {
            System.out.println("[SCRUTATEUR] Lecture de la clé impossible : " + e.getMessage());
            return;
        } finally {
            Arrays.fill(phrase, '\0');
        }

        // 3. Déchiffrement du total. Chaque bulletin vaut 0 ou 1, donc le
        //    nombre de Oui est entre 0 et le nombre de votants : c'est la borne B.
        System.out.println("[SCRUTATEUR] Déchiffrement du total...");
        long nbOui;
        try {
            BigInteger total = Dechiffrement.decrypt(agregat.getChiffre(),
                    BigInteger.valueOf(nbVotants), sk);
            nbOui = total.longValueExact();
        } catch (IllegalArgumentException | ArithmeticException e) {
            System.out.println("[SCRUTATEUR] Déchiffrement impossible : " + e.getMessage());
            return;
        }
        long nbNon = nbVotants - nbOui;

        System.out.println("\n=== RÉSULTAT DU RÉFÉRENDUM " + id + " ===");
        System.out.println("Votants : " + nbVotants);
        System.out.println("OUI     : " + nbOui + pourcentage(nbOui, nbVotants));
        System.out.println("NON     : " + nbNon + pourcentage(nbNon, nbVotants));

        // 4. Publication : définitive, donc on demande confirmation
        if (!SaisieScrutateur.demanderConfirmation("Publier ce résultat ? (o/n) : ")) {
            System.out.println("[SCRUTATEUR] Résultat non publié.");
            return;
        }
        String reponse = ScrutateurService.publierResultat(socket, id, nbOui, nbNon);
        System.out.println("[SCRUTATEUR] " + reponse);
    }

    private static String pourcentage(long n, long total) {
        if (total == 0) {
            return "";
        }
        return String.format(" (%.1f %%)", 100.0 * n / total);
    }
}
