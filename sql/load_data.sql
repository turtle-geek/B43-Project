-- usage: psql -d mydb -v csv=/data/SP500History.csv -f sql/load_data.sql

\set ON_ERROR_STOP on

CREATE TEMP TABLE StageHistory (
    Timestamp DATE,
    Open      FLOAT,
    High      FLOAT,
    Low       FLOAT,
    Close     FLOAT,
    Volume    BIGINT,
    Symbol    VARCHAR(5)
);

\copy StageHistory FROM 'C:\Users\sovie\Documents\GitHub\B43-Project/SP500History.csv' DELIMITER ',' CSV HEADER;

INSERT INTO Stock(Symbol)
SELECT DISTINCT Symbol FROM StageHistory;

INSERT INTO StockHistory(Symbol, Timestamp, Open, High, Low, Close, Volume)
SELECT Symbol, Timestamp, Open, High, Low, Close, Volume FROM StageHistory;

ANALYZE;

SELECT COUNT(*) AS stocks  FROM Stock;
SELECT COUNT(*) AS records FROM StockHistory;
