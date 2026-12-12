-- =====================================================================
-- SAE 3.01 - Vote electronique
-- DEPOUILLEMENT : a lancer apres 01_creation_tables et 02_procedures

SET SERVEROUTPUT ON;


-- Le resultat reste NULL tant que le referendum n'est pas depouille
ALTER TABLE Referendums ADD (nbOui NUMBER, nbNon NUMBER);


-- =====================================================================
-- PUBLIER LE RESULTAT
-- =====================================================================

CREATE OR REPLACE PROCEDURE publierResultat
    (p_idReferendum IN Referendums.idReferendum%TYPE,
     p_idScrutateur IN ClesReferendum.idScrutateur%TYPE,
     p_nbOui        IN Referendums.nbOui%TYPE,
     p_nbNon        IN Referendums.nbNon%TYPE,
     p_message      OUT VARCHAR) IS
    v_statut      Referendums.statutReferendum%TYPE;
    v_nbCles      NUMBER;
    v_nbBulletins NUMBER;
BEGIN
    -- 1. Le referendum existe-t-il ? NO_DATA_FOUND sinon
    SELECT statutReferendum INTO v_statut
    FROM Referendums
    WHERE idReferendum = p_idReferendum;

    -- 2. Seul le scrutateur qui a depose la cle peut publier
    SELECT COUNT(*) INTO v_nbCles
    FROM ClesReferendum
    WHERE idReferendum = p_idReferendum
      AND idScrutateur = p_idScrutateur;

    IF v_nbCles = 0 THEN
        p_message := 'Ce referendum est confie a un autre scrutateur';
        RETURN;
    END IF;

    -- 3. On ne publie qu'une fois, et seulement apres la cloture
    IF v_statut <> 'CLOTURE' THEN
        p_message := 'Ce referendum n''est pas cloture ou deja depouille';
        RETURN;
    END IF;

    -- 4. Le total annonce doit correspondre au nombre de bulletins
    SELECT COUNT(*) INTO v_nbBulletins
    FROM Bulletins
    WHERE idReferendum = p_idReferendum;

    IF p_nbOui < 0 OR p_nbNon < 0 OR p_nbOui + p_nbNon <> v_nbBulletins THEN
        p_message := 'Resultat incoherent avec le nombre de bulletins';
        RETURN;
    END IF;

    UPDATE Referendums
    SET nbOui = p_nbOui,
        nbNon = p_nbNon,
        statutReferendum = 'DEPOUILLE'
    WHERE idReferendum = p_idReferendum;
    COMMIT;
    p_message := 'OK';

EXCEPTION
    WHEN NO_DATA_FOUND THEN
        p_message := 'Ce referendum n''existe pas';
    WHEN OTHERS THEN
        ROLLBACK;
        p_message := 'Publication impossible';
END;
/
SHOW ERRORS;
