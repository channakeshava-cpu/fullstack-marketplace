
-- Add password storage to existing users.
-- BCrypt hashes will be stored here, never plain-text passwords.
ALTER TABLE users
    ADD COLUMN password VARCHAR(255);

-- Create roles.
CREATE TABLE roles (
                       id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                       name VARCHAR(50) NOT NULL UNIQUE
);

-- Map users to roles.
CREATE TABLE user_roles (
                            user_id BIGINT NOT NULL,
                            role_id BIGINT NOT NULL,

                            PRIMARY KEY (user_id, role_id),

                            CONSTRAINT fk_user_roles_user
                                FOREIGN KEY (user_id)
                                    REFERENCES users(id)
                                    ON DELETE CASCADE,

                            CONSTRAINT fk_user_roles_role
                                FOREIGN KEY (role_id)
                                    REFERENCES roles(id)
                                    ON DELETE CASCADE
);

-- Insert the initial marketplace roles.
INSERT INTO roles (name)
VALUES
    ('CUSTOMER'),
    ('SELLER'),
    ('ADMIN');
