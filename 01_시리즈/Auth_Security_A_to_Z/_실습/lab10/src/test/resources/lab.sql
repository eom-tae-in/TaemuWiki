CREATE TABLE role_registry (role_code VARCHAR(16) PRIMARY KEY);
INSERT INTO role_registry VALUES ('RIDER'),('MANAGER');
CREATE TABLE membership (
    issuer VARCHAR(128) NOT NULL, subject_id VARCHAR(40) NOT NULL,
    tenant VARCHAR(32) NOT NULL, app_role VARCHAR(16) NOT NULL,
    active BOOLEAN NOT NULL,
    PRIMARY KEY(issuer,subject_id,tenant),
    FOREIGN KEY (app_role) REFERENCES role_registry(role_code)
);
CREATE TABLE rental (
    tenant VARCHAR(32) NOT NULL, rental_id VARCHAR(32) NOT NULL,
    owner_issuer VARCHAR(128) NOT NULL, owner_id VARCHAR(40) NOT NULL,
    bike VARCHAR(32) NOT NULL, requested BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY(tenant,rental_id)
);
