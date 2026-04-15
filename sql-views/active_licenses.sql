-- View  : active_licenses
-- Status: UPDATED
-- Synced: 2026-04-02T17:13:19.453951300

CREATE OR REPLACE VIEW active_licenses AS
SELECT id, name, license FROM license WHERE value = 1;