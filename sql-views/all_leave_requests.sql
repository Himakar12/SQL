-- View  : all_leave_requests
-- Status: FETCHED
-- Synced: 2026-04-02T12:00:41.090525100

CREATE OR REPLACE VIEW all_leave_requests AS
select `leave_db`.`leave_table`.`id` AS `id`,`leave_db`.`leave_table`.`employee_name` AS `employee_name`,`leave_db`.`leave_table`.`leave_type` AS `leave_type`,`leave_db`.`leave_table`.`start_date` AS `start_date`,`leave_db`.`leave_table`.`end_date` AS `end_date`,`leave_db`.`leave_table`.`status` AS `status`,`leave_db`.`leave_table`.`created_at` AS `created_at` from `leave_db`.`leave_table`;