-- =====================================================
-- CLOUDVAULT V1
-- Initial Database Schema
-- =====================================================

-- 1. User accounts
CREATE TABLE cloudvault_users (
                                  id UUID NOT NULL,
                                  created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
                                  email VARCHAR(150) NOT NULL,
                                  enabled BOOLEAN NOT NULL,
                                  password_hash VARCHAR(100) NOT NULL,
                                  role VARCHAR(20) NOT NULL,
                                  username VARCHAR(50) NOT NULL,

                                  CONSTRAINT pk_cloudvault_users PRIMARY KEY (id),
                                  CONSTRAINT uk_cloudvault_users_username UNIQUE (username),
                                  CONSTRAINT uk_cloudvault_users_email UNIQUE (email),
                                  CONSTRAINT chk_cloudvault_users_role
                                      CHECK (role IN ('ADMIN', 'USER'))
);

-- 2. File metadata
CREATE TABLE files (
                       id UUID NOT NULL,
                       content_type VARCHAR(255),
                       file_size BIGINT,
                       normalized_filename VARCHAR(255) NOT NULL,
                       original_filename VARCHAR(255) NOT NULL,
                       sha256_hash VARCHAR(255),
                       storage_id VARCHAR(255) NOT NULL,
                       uploaded_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
                       version_number INTEGER NOT NULL,
                       owner_id UUID NOT NULL,

                       CONSTRAINT pk_files PRIMARY KEY (id),

                       CONSTRAINT uk_files_storage_id
                           UNIQUE (storage_id),

                       CONSTRAINT uk_files_owner_filename_version
                           UNIQUE (
                                   owner_id,
                                   normalized_filename,
                                   version_number
                               ),

                       CONSTRAINT fk_files_owner
                           FOREIGN KEY (owner_id)
                               REFERENCES cloudvault_users(id)
);

-- 3. Backup metadata
CREATE TABLE file_backups (
                              id UUID NOT NULL,
                              backup_storage_id VARCHAR(255) NOT NULL,
                              created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
                              original_storage_id VARCHAR(255) NOT NULL,
                              sha256_hash VARCHAR(64) NOT NULL,
                              status VARCHAR(255) NOT NULL,

                              CONSTRAINT pk_file_backups PRIMARY KEY (id),

                              CONSTRAINT uk_file_backups_backup_storage
                                  UNIQUE (backup_storage_id),

                              CONSTRAINT uk_file_backups_original_storage
                                  UNIQUE (original_storage_id)
);