CREATE TABLE movie_favorite (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    movie_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_movie_favorite_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    CONSTRAINT fk_movie_favorite_movie FOREIGN KEY (movie_id) REFERENCES movie(id),
    UNIQUE KEY uk_movie_favorite_user_movie (user_id, movie_id),
    INDEX idx_movie_favorite_user_created (user_id, created_at)
);
