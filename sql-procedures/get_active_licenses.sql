-- Procedure : get_active_licenses
-- Status    : UPDATED
-- Synced    : 2026-04-02T17:15:57.344077500

DELIMITER $$

CREATE PROCEDURE get_active_licenses()
BEGIN
SELECT id, name FROM license WHERE value = 1;
END $$

DELIMITER ;