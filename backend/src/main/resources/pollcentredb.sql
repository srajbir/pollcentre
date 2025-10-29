-- === POLLCENTRE DATABASE SCHEMA ===
CREATE DATABASE IF NOT EXISTS pollcentredb;
USE pollcentredb;

-- === USERS TABLE ===
CREATE TABLE users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(100) UNIQUE NOT NULL,
    username VARCHAR(100) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    role ENUM('admin', 'voter') DEFAULT 'voter',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- === POLLS TABLE ===
CREATE TABLE polls (
    poll_id INT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    created_by INT,
    start_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    end_time DATETIME,
    status ENUM('ongoing', 'finished') DEFAULT 'ongoing',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (created_by) REFERENCES users(user_id)
);

-- === OPTIONS TABLE ===
CREATE TABLE options (
    option_id INT AUTO_INCREMENT PRIMARY KEY,
    poll_id INT NOT NULL,
    option_text VARCHAR(255) NOT NULL,
    FOREIGN KEY (poll_id) REFERENCES polls(poll_id) ON DELETE CASCADE
);

-- === VOTES TABLE ===
CREATE TABLE votes (
    vote_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    poll_id INT NOT NULL,
    option_id INT NOT NULL,
    voted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,
    FOREIGN KEY (poll_id, option_id) REFERENCES options(poll_id, option_id) ON DELETE CASCADE,
    UNIQUE (user_id, poll_id)
);

INSERT INTO users (email, username, password, role) VALUES
('admin@pollcentre.com', 'Admin', 'admin123', 'admin'),
('voter1@pollcentre.com', 'Voter1', 'pass123', 'voter'),
('voter2@pollcentre.com', 'Voter2', 'pass123', 'voter'),
('voter3@pollcentre.com', 'Voter3', 'pass123', 'voter');

INSERT INTO polls (title, description, created_by, start_time, end_time, status) VALUES
('Favorite Color', 'Vote for your favorite color.', 1, '2025-10-25 09:00', '2025-10-30 18:00', 'ongoing'),
('Best Season', 'Choose the season you like the most.', 1, '2025-09-01 10:00', '2025-09-05 18:00', 'finished');

-- For Poll 1: Favorite Color
INSERT INTO options (poll_id, option_text) VALUES
(1, 'Red'),
(1, 'Blue'),
(1, 'Green');

-- For Poll 2: Best Season
INSERT INTO options (poll_id, option_text) VALUES
(2, 'Summer'),
(2, 'Winter'),
(2, 'Rainy');

-- Votes for Poll 1 (Ongoing)
INSERT INTO votes (user_id, poll_id, option_id) VALUES
(2, 1, 1), 
(3, 1, 2),
(2, 2, 4),
(3, 2, 4),
(4, 2, 5),
(4, 1, 2);

