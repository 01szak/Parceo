-- liquibase formatted sql
-- changeset 01szak:set_null_for_empty_countries
-- validCheckSum: ANY
-- preconditions onFail:MARK_RAN

UPDATE guest SET country = NULL where country = ''
