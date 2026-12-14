# SAE_3.01 Système de vote électronique sécurisé

Ce projet consiste à développer un **système de vote électronique sécurisé** permettant de créer et gérer des référendums en ligne au sein d'une entreprise.

L'application repose sur une architecture **client-serveur en Java**, utilisant des sockets pour les communications. La confidentialité des votes est assurée grâce au **chiffrement ElGamal**, permettant d'agréger les bulletins chiffrés sans avoir à les déchiffrer individuellement.

Le système permet notamment de :

- Gérer les électeurs et les référendums.
- Authentifier les utilisateurs selon leur rôle.
- Lancer, clôturer et dépouiller un référendum.
- Chiffrer et enregistrer les votes.
- Calculer et publier les résultats.
- Garantir la confidentialité et l'intégrité des votes.

## Configuration du serveur (poivre des mots de passe)

Les mots de passe sont hachés côté serveur avec la méthode demandé par le client, puis bcrypt (voir `MotDePasse`). Le poivre ne doit jamais être écrit dans le code ni poussé sur GitHub, à la place on le lit dans la variable d'environnement `SAE_POIVRE`, à définir avant de lancer le serveur.

```bash
openssl rand -base64 18        # génère un poivre (à faire une seule fois)
export SAE_POIVRE="le_résultat_de_la_commande"
```

Les tests unitaires de `MotDePasse` n'en ont pas besoin.

### Changer le poivre

À faire si le poivre a fuité (poussé sur GitHub par erreur, copié sur une machine non sûre…). On ne peut pas re-hacher une empreinte sans le mot de passe en clair : chaque compte est donc mis à jour **au moment où son propriétaire se connecte**.

1. Générer un nouveau poivre : `openssl rand -base64 18`.
2. Arrêter le serveur, puis le relancer avec les deux poivres :
   ```bash
   export SAE_POIVRE_ANCIEN="l_ancien_poivre"
   export SAE_POIVRE="le_nouveau_poivre"
   ```
3. Pendant la transition, à chaque connexion réussie avec l'ancien poivre, le serveur refait l'empreinte avec le nouveau (message `Empreinte de ... refaite avec le nouveau poivre` dans ses logs). Les utilisateurs ne voient rien.
4. Fin de la transition : retirer `SAE_POIVRE_ANCIEN` et relancer le serveur. Les comptes qui ne se sont pas connectés entre-temps ne peuvent plus se connecter : l'organisateur leur redonne un mot de passe provisoire (ils devront le changer).

Sans `SAE_POIVRE_ANCIEN`, changer `SAE_POIVRE` rend toutes les empreintes illisibles d'un coup. Si le poivre **et** la base ont fuité ensemble, ne pas faire de transition : redonner directement un mot de passe provisoire à tout le monde.

## Démarrage du sprint 1

- [Schéma et règles de la base de données](bdd/README.md)
- [Arborescence Java proposée et revue des diagrammes de séquence système](docs/architecture/arborescence-et-dss.md)

Le dépôt contient encore une maquette HTML de connexion. Le cœur demandé par le sujet reste constitué de trois programmes Java : client électeur, urne serveur et scrutateur.

## Lancer le projet

### Prérequis

- Java 21 (`java -version`)
- Maven 3.8 ou plus (`mvn -v`)
- Un compte sur la base Oracle de l'IUT

### 1. Compiler

Depuis la racine du dépôt, une fois au début et après chaque `git pull` :

```bash
mvn -q clean install -DskipTests
```

Cette commande installe les modules partagés (`proto-shared`, `crypto`, `tls-shared`) dans le dépôt Maven local. Sans elle, les autres modules ne compilent pas.

### 2. Variables d'environnement

À définir **dans chaque terminal** qui lance le serveur ou le scrutateur. Elles ne se transmettent pas d'un terminal à l'autre.

```bash
export ORACLE_URL="jdbc:oracle:thin:@orainfo.iutmontp.univ-montp2.fr:1521/IUT"
export ORACLE_USER="votre_login_oracle"
read -s -p "Mot de passe Oracle : " ORACLE_PASSWORD; export ORACLE_PASSWORD; echo
export SAE_POIVRE="le_poivre_de_l_equipe"
```

Le `read -s` évite que le mot de passe reste dans l'historique du shell.

**Le piège à connaître :** le serveur et `OutilComptesEssai` doivent tourner avec **exactement le même** `SAE_POIVRE`. S'ils diffèrent, les connexions échouent avec le bon mot de passe, sans message explicite. Cela nous a coûté une demi-heure le matin d'une démonstration.

### 3. Certificats TLS

Les échanges entre les applications et l'urne passent par TLS. Chaque machine génère son propre certificat de développement, une seule fois :

```bash
bash certs/Generer_Certs.sh
```

Le script demande un mot de passe de keystore et produit `serveur.p12`, `serveur.crt`, `client-truststore.p12` et `tls.properties` dans `certs/`. **Ces fichiers ne doivent jamais être commités** : ils contiennent la clé privée du serveur et le mot de passe en clair. Le `.gitignore` les exclut, mais vérifiez avec `git status` après la première génération.

Si le TLS pose problème, on repasse en sockets simples sans recompiler :

```bash
export SAE_TLS=false
```

Le client affiche alors un avertissement, puisque le mot de passe circule en clair. À n'utiliser qu'en dépannage.

### 4. Lancer les trois applications

Un terminal par application.

```bash
# L'urne (le serveur) — à lancer en premier
mvn -q -pl app-systeme exec:java -Dexec.mainClass=systeme.systeme

# L'électeur, en console
mvn -q -pl app-electeur exec:java -Dexec.mainClass=electeur.electeur

# L'électeur, en interface graphique
mvn -pl app-electeur javafx:run

# Le scrutateur
mvn -q -pl app-scrutateur exec:java -Dexec.mainClass=scrutateur.scrutateur
```

L'application électeur en console sert aussi à l'organisateur : les options 1, 4, 5, 6, 7 et 8 sont réservées à ce rôle et refusées aux autres.

### 5. Comptes d'essai

```bash
mvn -q -pl app-systeme exec:java \
    -Dexec.mainClass=systeme.persistance.tests.OutilComptesEssai \
    -Dexec.classpathScope=test
```

L'outil est dans les sources de test, d'où l'option `classpathScope`. Il remet les comptes de démonstration à un mot de passe connu, en utilisant le `SAE_POIVRE` du terminal courant.

### Dérouler un référendum complet

L'ordre compte : `lancerReferendum` refuse un scrutin qui n'a pas de clé publique.

1. **Scrutateur** — se connecter, générer les clés pour le référendum, envoyer la clé publique. La clé privée reste sur la machine, chiffrée par une phrase de passe, dans `~/.sae-scrutateur/cles/`. Sans cette phrase, le dépouillement est impossible.
2. **Organisateur** — inscrire les électeurs au référendum, puis le lancer.
3. **Électeurs** — se connecter et voter. Le bulletin est chiffré sur le poste de l'électeur : le serveur ne voit jamais le choix.
4. **Organisateur** — clôturer. Le serveur agrège les bulletins en un seul chiffré.
5. **Scrutateur** — déchiffrer le total et publier le résultat.

La création d'un référendum passe encore par SQL (procédure `creerReferendum`) : elle n'est pas encore accessible depuis l'application.
