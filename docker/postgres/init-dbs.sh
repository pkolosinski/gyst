#!/bin/sh
# Runs once, on first start with an empty data volume. Recreate the volume (`just down -v`) to re-run.
set -eu

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-SQL
	CREATE ROLE powersync_role WITH REPLICATION BYPASSRLS LOGIN PASSWORD '$POSTGRES_PASSWORD';
	GRANT SELECT ON ALL TABLES IN SCHEMA public TO powersync_role;
	ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO powersync_role;
	-- PowerSync requires this exact publication name.
	CREATE PUBLICATION powersync FOR ALL TABLES;

	CREATE ROLE powersync_storage WITH LOGIN PASSWORD '$POSTGRES_PASSWORD';
	CREATE DATABASE "$GYST_POWERSYNC_DB" OWNER powersync_storage;
SQL
