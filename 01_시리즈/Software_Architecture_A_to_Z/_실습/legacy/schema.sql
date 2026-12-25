-- 옛 시스템의 표. 언제부터 있었는지 아무도 몰라요
CREATE SCHEMA s52;
CREATE TABLE s52.rental(id text PRIMARY KEY, rider text, bike text, minutes int, returned boolean DEFAULT false);
CREATE TABLE s52.point(rider text, amount int, why text);
-- #region trigger
CREATE FUNCTION s52.first_ride() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.returned AND NOT EXISTS (
            SELECT 1 FROM s52.point WHERE rider = NEW.rider) THEN
        INSERT INTO s52.point VALUES (NEW.rider, 500, 'WELCOME');
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER first_ride AFTER UPDATE ON s52.rental
    FOR EACH ROW EXECUTE FUNCTION s52.first_ride();
-- #endregion
