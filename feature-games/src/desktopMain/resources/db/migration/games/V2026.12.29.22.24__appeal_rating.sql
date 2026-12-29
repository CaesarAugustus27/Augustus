ALTER TABLE games.ratings
    ADD COLUMN appeal_rating integer,
    ADD CONSTRAINT ratings_any_rating_check
        CHECK (num_nonnulls(story_rating, gameplay_rating, atmosphere_rating, appeal_rating) > 0);
