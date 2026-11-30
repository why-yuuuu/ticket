CREATE TABLE recommendation_request (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NULL,
    city_code VARCHAR(20),
    preferred_genre VARCHAR(60),
    algorithm_version VARCHAR(30) NOT NULL,
    recommended_movie_ids VARCHAR(500) NOT NULL,
    duration_ms INT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_recommendation_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    INDEX idx_recommendation_created (created_at)
);

