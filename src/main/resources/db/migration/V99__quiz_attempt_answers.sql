-- Quizzes were graded in the browser and the score was posted to the server,
-- which stored whatever number arrived. A learner could send {"score": 100} for
-- any quiz and pass it -- and since passing the assessment now completes the
-- course and issues the certificate, every certificate was forgeable from the
-- developer console.
--
-- Grading moves to the server, which needs the answers rather than a score. They
-- are kept so a learner can see which questions they got wrong, which nothing
-- could show: the breakdown appeared once in a dialog and was then gone.
ALTER TABLE quiz_attempts
    ADD COLUMN IF NOT EXISTS answers_json TEXT;

COMMENT ON COLUMN quiz_attempts.answers_json
    IS 'What the learner chose, per question, so an attempt can be reviewed.';
