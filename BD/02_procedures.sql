-- =====================================================================
-- SAE 3.01 - Vote electronique - Sprint 1

SET SERVEROUTPUT ON;


-- =====================================================================
-- S'AUTHENTIFIER
-- =====================================================================

CREATE OR REPLACE PROCEDURE echecConnexion
    (p_identifiant IN Utilisateurs.identifiantUtilisateur%TYPE,
     p_message OUT VARCHAR) IS
    v_idUtilisateur Utilisateurs.idUtilisateur%TYPE;
    v_tentatives    Utilisateurs.tentativesEchouees%TYPE;
BEGIN
    SELECT idUtilisateur, tentativesEchouees
    INTO v_idUtilisateur, v_tentatives
    FROM Utilisateurs
    WHERE identifiantUtilisateur = p_identifiant;

    v_tentatives := v_tentatives + 1;

    IF v_tentatives >= 3 THEN
        UPDATE Utilisateurs
        SET tentativesEchouees = v_tentatives,
            verrouilleJusqua = SYSDATE + 15/1440
        WHERE idUtilisateur = v_idUtilisateur;
        p_message := 'Compte bloque 15 minutes apres 3 echecs';
    ELSE
        UPDATE Utilisateurs
        SET tentativesEchouees = v_tentatives
        WHERE idUtilisateur = v_idUtilisateur;
        p_message := 'Identifiant ou mot de passe incorrect';
    END IF;

    COMMIT;

EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_message := 'Identifiant ou mot de passe incorrect';
END;
/
SHOW ERRORS;


CREATE OR REPLACE PROCEDURE succesConnexion
    (p_identifiant IN Utilisateurs.identifiantUtilisateur%TYPE,
     p_message OUT VARCHAR) IS
    rty_utilisateur Utilisateurs%ROWTYPE;
BEGIN
    SELECT * INTO rty_utilisateur
    FROM Utilisateurs
    WHERE identifiantUtilisateur = p_identifiant;

    IF rty_utilisateur.actifUtilisateur = 0 THEN
        p_message := 'Compte desactive';
    ELSIF rty_utilisateur.verrouilleJusqua IS NOT NULL
          AND rty_utilisateur.verrouilleJusqua > SYSDATE THEN
        p_message := 'Compte bloque jusqu''a '
                     || TO_CHAR(rty_utilisateur.verrouilleJusqua, 'HH24:MI');
    ELSE
        UPDATE Utilisateurs
        SET tentativesEchouees = 0,
            verrouilleJusqua = NULL
        WHERE idUtilisateur = rty_utilisateur.idUtilisateur;
        COMMIT;
		
        IF rty_utilisateur.doitChangerMdp = 1 THEN
            p_message := 'CHANGER_MDP';
        ELSE
            p_message := 'OK';
        END IF;
    END IF;

EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_message := 'Identifiant ou mot de passe incorrect';
END;
/
SHOW ERRORS;


-- =====================================================================
-- GERER LES ELECTEURS
-- =====================================================================

CREATE OR REPLACE PROCEDURE ajouterElecteur
    (p_idUtilisateur IN Utilisateurs.idUtilisateur%TYPE,
     p_identifiant   IN Utilisateurs.identifiantUtilisateur%TYPE,
     p_mdpHash       IN Utilisateurs.mdpHashUtilisateur%TYPE,
     p_nom           IN Electeurs.nomElecteur%TYPE,
     p_prenom        IN Electeurs.prenomElecteur%TYPE,
     p_message       OUT VARCHAR) IS
BEGIN
    INSERT INTO Utilisateurs
      (idUtilisateur, identifiantUtilisateur, mdpHashUtilisateur, roleUtilisateur)
    VALUES (p_idUtilisateur, p_identifiant, p_mdpHash, 'ELECTEUR');

    INSERT INTO Electeurs (idUtilisateur, nomElecteur, prenomElecteur)
    VALUES (p_idUtilisateur, p_nom, p_prenom);

    COMMIT;
    p_message := 'OK';

EXCEPTION
    WHEN DUP_VAL_ON_INDEX THEN
        ROLLBACK;
        p_message := 'Cet identifiant est deja utilise';
    WHEN OTHERS THEN
        ROLLBACK;
        p_message := 'Ajout impossible';
END;
/
SHOW ERRORS;


CREATE OR REPLACE PROCEDURE modifierElecteur
    (p_idUtilisateur IN Electeurs.idUtilisateur%TYPE,
     p_identifiant   IN Utilisateurs.identifiantUtilisateur%TYPE,
     p_nom           IN Electeurs.nomElecteur%TYPE,
     p_prenom        IN Electeurs.prenomElecteur%TYPE,
     p_message       OUT VARCHAR) IS
    v_nbElecteurs NUMBER;
BEGIN
    SELECT COUNT(*) INTO v_nbElecteurs
    FROM Electeurs
    WHERE idUtilisateur = p_idUtilisateur;

    IF v_nbElecteurs = 0 THEN
        p_message := 'Cet electeur n''existe pas';
    ELSE
        UPDATE Utilisateurs
        SET identifiantUtilisateur = p_identifiant
        WHERE idUtilisateur = p_idUtilisateur;

        UPDATE Electeurs
        SET nomElecteur = p_nom,
            prenomElecteur = p_prenom
        WHERE idUtilisateur = p_idUtilisateur;

        COMMIT;
        p_message := 'OK';
    END IF;

EXCEPTION
    WHEN DUP_VAL_ON_INDEX THEN
        ROLLBACK;
        p_message := 'Cet identifiant est deja utilise';
    WHEN OTHERS THEN
        ROLLBACK;
        p_message := 'Modification impossible';
END;
/
SHOW ERRORS;


CREATE OR REPLACE PROCEDURE supprimerElecteur
    (p_idUtilisateur IN Electeurs.idUtilisateur%TYPE,
     p_message OUT VARCHAR) IS
    v_nbVotesEmis NUMBER;
    v_nomElecteur Electeurs.nomElecteur%TYPE;
BEGIN
    SELECT nomElecteur INTO v_nomElecteur
    FROM Electeurs
    WHERE idUtilisateur = p_idUtilisateur;

    SELECT COUNT(*) INTO v_nbVotesEmis
    FROM Inscriptions
    WHERE idUtilisateur = p_idUtilisateur
      AND dateVote IS NOT NULL;

    IF v_nbVotesEmis > 0 THEN
        UPDATE Utilisateurs
        SET actifUtilisateur = 0
        WHERE idUtilisateur = p_idUtilisateur;
        COMMIT;
        p_message := 'Electeur ayant deja vote : compte desactive, '
                     || 'suppression impossible';
    ELSE
        DELETE FROM Inscriptions WHERE idUtilisateur = p_idUtilisateur;
        DELETE FROM Electeurs    WHERE idUtilisateur = p_idUtilisateur;
        DELETE FROM Utilisateurs WHERE idUtilisateur = p_idUtilisateur;
        COMMIT;
        p_message := 'OK';
    END IF;

EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_message := 'Cet electeur n''existe pas';
    WHEN OTHERS THEN
        ROLLBACK;
        p_message := 'Suppression impossible';
END;
/
SHOW ERRORS;


-- =====================================================================
-- GERER LES REFERENDUMS
-- =====================================================================

CREATE OR REPLACE PROCEDURE creerReferendum
    (p_idReferendum   IN Referendums.idReferendum%TYPE,
     p_titre          IN Referendums.titreReferendum%TYPE,
     p_question       IN Referendums.questionReferendum%TYPE,
     p_dateOuverture  IN Referendums.dateOuverture%TYPE,
     p_dateFermeture  IN Referendums.dateFermeture%TYPE,
     p_idOrganisateur IN Referendums.idOrganisateur%TYPE,
     p_message        OUT VARCHAR) IS
    v_role Utilisateurs.roleUtilisateur%TYPE;
BEGIN
    SELECT roleUtilisateur INTO v_role
    FROM Utilisateurs
    WHERE idUtilisateur = p_idOrganisateur;

    IF v_role <> 'ORGANISATEUR' THEN
        p_message := 'Seul un organisateur peut creer un referendum';
    ELSIF p_dateOuverture >= p_dateFermeture THEN
        p_message := 'La date de fin doit etre apres la date de debut';
    ELSE
        INSERT INTO Referendums
          (idReferendum, titreReferendum, questionReferendum,
           dateOuverture, dateFermeture, idOrganisateur)
        VALUES (p_idReferendum, p_titre, p_question,
                p_dateOuverture, p_dateFermeture, p_idOrganisateur);
        COMMIT;
        p_message := 'OK';
    END IF;

EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_message := 'Cet organisateur n''existe pas';
    WHEN DUP_VAL_ON_INDEX THEN
        ROLLBACK;
        p_message := 'Ce numero de referendum existe deja';
    WHEN OTHERS THEN
        ROLLBACK;
        p_message := 'Creation impossible';
END;
/
SHOW ERRORS;


CREATE OR REPLACE PROCEDURE modifierReferendum
    (p_idReferendum  IN Referendums.idReferendum%TYPE,
     p_titre         IN Referendums.titreReferendum%TYPE,
     p_question      IN Referendums.questionReferendum%TYPE,
     p_dateOuverture IN Referendums.dateOuverture%TYPE,
     p_dateFermeture IN Referendums.dateFermeture%TYPE,
     p_message       OUT VARCHAR) IS
    v_statut Referendums.statutReferendum%TYPE;
BEGIN
    SELECT statutReferendum INTO v_statut
    FROM Referendums
    WHERE idReferendum = p_idReferendum;

    IF v_statut <> 'EN_PREPARATION' THEN
        p_message := 'Referendum deja lance : modification refusee';
    ELSIF p_dateOuverture >= p_dateFermeture THEN
        p_message := 'La date de fin doit etre apres la date de debut';
    ELSE
        UPDATE Referendums
        SET titreReferendum = p_titre,
            questionReferendum = p_question,
            dateOuverture = p_dateOuverture,
            dateFermeture = p_dateFermeture
        WHERE idReferendum = p_idReferendum;
        COMMIT;
        p_message := 'OK';
    END IF;

EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_message := 'Ce referendum n''existe pas';
    WHEN OTHERS THEN
        ROLLBACK;
        p_message := 'Modification impossible';
END;
/
SHOW ERRORS;


CREATE OR REPLACE PROCEDURE supprimerReferendum
    (p_idReferendum IN Referendums.idReferendum%TYPE,
     p_message      OUT VARCHAR) IS
    v_statut Referendums.statutReferendum%TYPE;
BEGIN
    SELECT statutReferendum INTO v_statut
    FROM Referendums
    WHERE idReferendum = p_idReferendum;

    IF v_statut <> 'EN_PREPARATION' THEN
        p_message := 'Referendum deja lance : suppression refusee';
    ELSE
        DELETE FROM Inscriptions   WHERE idReferendum = p_idReferendum;
        DELETE FROM Referendums    WHERE idReferendum = p_idReferendum;
        COMMIT;
        p_message := 'OK';
    END IF;

EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_message := 'Ce referendum n''existe pas';
    WHEN OTHERS THEN
        ROLLBACK;
        p_message := 'Suppression impossible';
END;
/
SHOW ERRORS;
--------------------------------------------------------------------
-- Inscrire un electeur a un referendum
--------------------------------------------------------------------
CREATE OR REPLACE PROCEDURE inscrireElecteurReferendum
    (p_idReferendum  IN Referendums.idReferendum%TYPE,
     p_idUtilisateur IN Electeurs.idUtilisateur%TYPE,
     p_message       OUT VARCHAR) IS
    v_statut      Referendums.statutReferendum%TYPE;
    v_nbElecteurs NUMBER;
BEGIN
    -- 1. Le referendum existe-t-il ? NO_DATA_FOUND sinon
    SELECT statutReferendum INTO v_statut
    FROM Referendums
    WHERE idReferendum = p_idReferendum;

    -- 2. On n'inscrit personne sur un scrutin deja lance
    IF v_statut <> 'EN_PREPARATION' THEN
        p_message := 'Referendum deja lance : inscription impossible';
        RETURN;
    END IF;

    -- 3. L'electeur existe-t-il ?
    SELECT COUNT(*) INTO v_nbElecteurs
    FROM Electeurs
    WHERE idUtilisateur = p_idUtilisateur;

    IF v_nbElecteurs = 0 THEN
        p_message := 'Cet electeur n''existe pas';
        RETURN;
    END IF;

    -- 4. Inscription : la cle primaire (idReferendum, idUtilisateur)
    --    refuse d'elle-meme les doublons
    INSERT INTO Inscriptions (idReferendum, idUtilisateur)
    VALUES (p_idReferendum, p_idUtilisateur);
    COMMIT;
    p_message := 'OK';

EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_message := 'Ce referendum n''existe pas';
    WHEN DUP_VAL_ON_INDEX THEN
        ROLLBACK;
        p_message := 'Cet electeur est deja inscrit a ce referendum';
    WHEN OTHERS THEN
        ROLLBACK;
        p_message := 'Inscription impossible';
END;
/
SHOW ERRORS
	
--------------------------------------------------------------------
-- Attribuer la cle publique d'un scrutateur a un referendum
--------------------------------------------------------------------
CREATE OR REPLACE PROCEDURE attribuerClePublique
    (p_idReferendum IN Referendums.idReferendum%TYPE,
     p_idScrutateur IN Utilisateurs.idUtilisateur%TYPE,
     p_clePublique  IN ClesReferendum.clePublique%TYPE,
     p_message      OUT VARCHAR) IS
    v_statut Referendums.statutReferendum%TYPE;
    v_role   Utilisateurs.roleUtilisateur%TYPE;
BEGIN
    SELECT statutReferendum INTO v_statut
    FROM Referendums
    WHERE idReferendum = p_idReferendum;

    IF v_statut <> 'EN_PREPARATION' THEN
        p_message := 'Referendum deja lance : la cle ne peut plus changer';
        RETURN;
    END IF;

    SELECT roleUtilisateur INTO v_role
    FROM Utilisateurs
    WHERE idUtilisateur = p_idScrutateur;

    IF v_role <> 'SCRUTATEUR' THEN
        p_message := 'Cet utilisateur n''est pas scrutateur';
        RETURN;
    END IF;

    INSERT INTO ClesReferendum (idReferendum, idScrutateur, clePublique)
    VALUES (p_idReferendum, p_idScrutateur, p_clePublique);
    COMMIT;
    p_message := 'OK';

EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_message := 'Ce referendum ou ce scrutateur n''existe pas';
    WHEN DUP_VAL_ON_INDEX THEN
        ROLLBACK;
        p_message := 'Ce referendum a deja une cle publique';
    WHEN OTHERS THEN
        ROLLBACK;
        p_message := 'Attribution impossible';
END;
/

-- =====================================================================
-- VOTER
-- =====================================================================
-- Enregistre un bulletin chiffre. p_code vaut :
-- OK, REFERENDUM_INCONNU, REFERENDUM_FERME, NON_INSCRIT, DEJA_VOTE

CREATE OR REPLACE PROCEDURE enregistrerVote (
    p_idReferendum IN Referendums.idReferendum%TYPE,
    p_idElecteur   IN Inscriptions.idUtilisateur%TYPE,
    p_bulletinU    IN RAW,
    p_bulletinV    IN RAW,
    p_code         OUT VARCHAR2
) IS
    v_nbRef      NUMBER;
    v_statut     Referendums.statutReferendum%TYPE;
    v_fermeture  Referendums.dateFermeture%TYPE;
    v_nbInscrit  NUMBER;
    v_dateVote   Inscriptions.dateVote%TYPE;
BEGIN
    -- Vérification si le référendum existe
    SELECT COUNT(*) INTO v_nbRef
    FROM Referendums
    WHERE idReferendum = p_idReferendum;

    IF v_nbRef = 0 THEN
            p_code := 'REFERENDUM_INCONNU';
            RETURN;
    END IF;

    -- Vérifier s'il est ouvert
    SELECT statutReferendum, dateFermeture INTO v_statut, v_fermeture
    FROM Referendums
    WHERE idReferendum = p_idReferendum;

    IF v_statut <> 'OUVERT' OR SYSDATE > v_fermeture THEN
            p_code := 'REFERENDUM_FERME';
            RETURN;
    END IF;

    -- Vérifier si l'électeur est inscrit
    SELECT COUNT(*) INTO v_nbInscrit
    FROM Inscriptions
    WHERE idReferendum = p_idReferendum
      AND idUtilisateur = p_idElecteur;

    IF v_nbInscrit = 0 THEN
            p_code := 'NON_INSCRIT';
            RETURN;
    END IF;

    -- Pas de doublons
    -- FOR UPDATE : deux envois simultanés passent l'un après l'autre
    SELECT dateVote INTO v_dateVote
    FROM Inscriptions
    WHERE idReferendum = p_idReferendum
      AND idUtilisateur = p_idElecteur
    FOR UPDATE;

    IF v_dateVote IS NOT NULL THEN
            ROLLBACK;
            p_code := 'DEJA_VOTE';
            RETURN;
    END IF;

    -- Tout est bon !
    INSERT INTO Bulletins (idBulletin, idReferendum, bulletinU, bulletinV)
    VALUES (seqBulletin.NEXTVAL, p_idReferendum, p_bulletinU, p_bulletinV);

    UPDATE Inscriptions
    SET dateVote = SYSDATE
    WHERE idReferendum = p_idReferendum
      AND idUtilisateur = p_idElecteur;

    COMMIT;
    p_code := 'OK';
    -- Pas de WHEN OTHERS : l'erreur Oracle remonte au serveur Java, qui l'affiche
END;
/
SHOW ERRORS;


--------------------------------------------------------------------
CREATE OR REPLACE PROCEDURE lancerReferendum
    (p_idReferendum IN Referendums.idReferendum%TYPE,
     p_message      OUT VARCHAR) IS
    v_statut   Referendums.statutReferendum%TYPE;
    v_nbCles   NUMBER;
    v_nbInscr  NUMBER;
BEGIN
    SELECT statutReferendum INTO v_statut
    FROM Referendums
    WHERE idReferendum = p_idReferendum;

    IF v_statut <> 'EN_PREPARATION' THEN
        p_message := 'Ce referendum n''est plus en preparation';
        RETURN;
    END IF;

    -- Sans cle publique, aucun bulletin ne peut etre chiffre
    SELECT COUNT(*) INTO v_nbCles
    FROM ClesReferendum
    WHERE idReferendum = p_idReferendum;

    IF v_nbCles = 0 THEN
        p_message := 'Aucune cle publique : lancement impossible';
        RETURN;
    END IF;

    -- Un scrutin sans electeur inscrit n'a pas de sens
    SELECT COUNT(*) INTO v_nbInscr
    FROM Inscriptions
    WHERE idReferendum = p_idReferendum;

    IF v_nbInscr = 0 THEN
        p_message := 'Aucun electeur inscrit : lancement impossible';
        RETURN;
    END IF;

    UPDATE Referendums
    SET statutReferendum = 'OUVERT'
    WHERE idReferendum = p_idReferendum;
    COMMIT;
    p_message := 'OK';

EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_message := 'Ce referendum n''existe pas';
    WHEN OTHERS THEN
        ROLLBACK;
        p_message := 'Lancement impossible';
END;
/
SHOW ERRORS;

--------------------------------------------------------------------
CREATE OR REPLACE PROCEDURE cloturerReferendum
    (p_idReferendum IN Referendums.idReferendum%TYPE,
     p_message      OUT VARCHAR) IS
    v_statut Referendums.statutReferendum%TYPE;
BEGIN
    SELECT statutReferendum INTO v_statut
    FROM Referendums
    WHERE idReferendum = p_idReferendum;

    IF v_statut <> 'OUVERT' THEN
        p_message := 'Ce referendum n''est pas ouvert';
        RETURN;
    END IF;

    UPDATE Referendums
    SET statutReferendum = 'CLOTURE'
    WHERE idReferendum = p_idReferendum;
    COMMIT;
    p_message := 'OK';

EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_message := 'Ce referendum n''existe pas';
    WHEN OTHERS THEN
        ROLLBACK;
        p_message := 'Cloture impossible';
END;
/
SHOW ERRORS;
