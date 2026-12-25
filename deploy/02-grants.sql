-- The official image initially grants ALL on taskflow.* to MYSQL_USER.
-- Schema creation, restores and maintenance use the local root account only.
REVOKE ALL PRIVILEGES ON `taskflow`.* FROM 'taskflow_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON `taskflow`.* TO 'taskflow_app'@'%';
