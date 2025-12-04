package net.fectra.fectraCreators.database;

import net.fectra.fectraCreators.FectraCreators;
import net.fectra.fectraCreators.models.CreatorCode;
import net.fectra.fectraCreators.models.Supporter;

import java.sql.*;
import java.util.*;

public class DatabaseManager {

    private final FectraCreators plugin;
    private Connection connection;

    public DatabaseManager(FectraCreators plugin) {
        this.plugin = plugin;
    }

    public void initialize() {
        try {
            String type = plugin.getConfig().getString("database.type", "H2");

            if (type.equalsIgnoreCase("MySQL")) {
                initializeMySQL();
            } else {
                initializeH2();
            }

            createTables();
            plugin.getLogger().info("Datenbank erfolgreich initialisiert!");
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Initialisieren der Datenbank: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void initializeH2() throws SQLException {
        try {
            Class.forName("org.h2.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("H2 Driver nicht gefunden!", e);
        }

        String path = plugin.getDataFolder().getAbsolutePath() + "/database";
        connection = DriverManager.getConnection("jdbc:h2:" + path + ";MODE=MySQL", "sa", "");
    }

    private void initializeMySQL() throws SQLException {
        String host = plugin.getConfig().getString("database.host", "localhost");
        int port = plugin.getConfig().getInt("database.port", 3306);
        String database = plugin.getConfig().getString("database.database", "fectra_creators");
        String username = plugin.getConfig().getString("database.username", "root");
        String password = plugin.getConfig().getString("database.password", "");

        String url = "jdbc:mysql://" + host + ":" + port + "/" + database + "?useSSL=false&autoReconnect=true";
        connection = DriverManager.getConnection(url, username, password);
    }

    private void createTables() throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            // Creator Codes Tabelle
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS creator_codes (
                    code VARCHAR(16) PRIMARY KEY,
                    owner_uuid VARCHAR(36) NOT NULL,
                    owner_name VARCHAR(16) NOT NULL,
                    twitch_username VARCHAR(64),
                    youtube_channel_id VARCHAR(64),
                    created_at BIGINT NOT NULL,
                    total_earnings BIGINT DEFAULT 0,
                    total_supporters INT DEFAULT 0,
                    active BOOLEAN DEFAULT TRUE
                )
            """);

            // Supporter Tabelle
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS supporters (
                    player_uuid VARCHAR(36) PRIMARY KEY,
                    player_name VARCHAR(16) NOT NULL,
                    supported_code VARCHAR(16),
                    activated_at BIGINT,
                    last_renewal BIGINT,
                    total_online_time BIGINT DEFAULT 0,
                    FOREIGN KEY (supported_code) REFERENCES creator_codes(code) ON DELETE SET NULL
                )
            """);

            // Rang-Preise Tabelle
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS rank_prices (
                    rank_name VARCHAR(64) PRIMARY KEY,
                    price_cents INT NOT NULL,
                    percentage DOUBLE
                )
            """);

            // Earnings History Tabelle
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS earnings_history (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    creator_code VARCHAR(16) NOT NULL,
                    amount_cents BIGINT NOT NULL,
                    source VARCHAR(32) NOT NULL,
                    source_player VARCHAR(36),
                    timestamp BIGINT NOT NULL,
                    FOREIGN KEY (creator_code) REFERENCES creator_codes(code) ON DELETE CASCADE
                )
            """);
        }
    }

    public Connection getConnection() {
        return connection;
    }

    public void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                plugin.getLogger().severe("Fehler beim Schließen der Datenbankverbindung: " + e.getMessage());
            }
        }
    }

    // ========================================
    //    Creator Code Methoden
    // ========================================

    public void saveCreatorCode(CreatorCode code) {
        String sql = """
            MERGE INTO creator_codes (code, owner_uuid, owner_name, twitch_username, youtube_channel_id, 
                                       created_at, total_earnings, total_supporters, active)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, code.getCode());
            stmt.setString(2, code.getOwnerUUID().toString());
            stmt.setString(3, code.getOwnerName());
            stmt.setString(4, code.getTwitchUsername());
            stmt.setString(5, code.getYoutubeChannelId());
            stmt.setLong(6, code.getCreatedAt());
            stmt.setLong(7, code.getTotalEarnings());
            stmt.setInt(8, code.getTotalSupporters());
            stmt.setBoolean(9, code.isActive());
            stmt.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Speichern des Creator-Codes: " + e.getMessage());
        }
    }

    public CreatorCode getCreatorCode(String code) {
        String sql = "SELECT * FROM creator_codes WHERE code = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, code);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return resultSetToCreatorCode(rs);
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Laden des Creator-Codes: " + e.getMessage());
        }

        return null;
    }

    public CreatorCode getCreatorCodeByOwner(UUID ownerUUID) {
        String sql = "SELECT * FROM creator_codes WHERE owner_uuid = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, ownerUUID.toString());
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return resultSetToCreatorCode(rs);
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Laden des Creator-Codes: " + e.getMessage());
        }

        return null;
    }

    public List<CreatorCode> getAllCreatorCodes() {
        List<CreatorCode> codes = new ArrayList<>();
        String sql = "SELECT * FROM creator_codes";

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                codes.add(resultSetToCreatorCode(rs));
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Laden aller Creator-Codes: " + e.getMessage());
        }

        return codes;
    }

    public boolean deleteCreatorCode(String code) {
        String sql = "DELETE FROM creator_codes WHERE code = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, code);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Löschen des Creator-Codes: " + e.getMessage());
        }

        return false;
    }

    public boolean creatorCodeExists(String code) {
        String sql = "SELECT 1 FROM creator_codes WHERE code = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, code);
            return stmt.executeQuery().next();
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler bei der Prüfung des Creator-Codes: " + e.getMessage());
        }

        return false;
    }

    private CreatorCode resultSetToCreatorCode(ResultSet rs) throws SQLException {
        CreatorCode code = new CreatorCode(
            rs.getString("code"),
            UUID.fromString(rs.getString("owner_uuid")),
            rs.getString("owner_name")
        );
        code.setTwitchUsername(rs.getString("twitch_username"));
        code.setYoutubeChannelId(rs.getString("youtube_channel_id"));
        code.setCreatedAt(rs.getLong("created_at"));
        code.setTotalEarnings(rs.getLong("total_earnings"));
        code.setTotalSupporters(rs.getInt("total_supporters"));
        code.setActive(rs.getBoolean("active"));
        return code;
    }

    // ========================================
    //    Supporter Methoden
    // ========================================

    public void saveSupporter(Supporter supporter) {
        String sql = """
            MERGE INTO supporters (player_uuid, player_name, supported_code, activated_at, 
                                   last_renewal, total_online_time)
            VALUES (?, ?, ?, ?, ?, ?)
        """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, supporter.getPlayerUUID().toString());
            stmt.setString(2, supporter.getPlayerName());
            stmt.setString(3, supporter.getSupportedCode());
            stmt.setLong(4, supporter.getActivatedAt());
            stmt.setLong(5, supporter.getLastRenewal());
            stmt.setLong(6, supporter.getTotalOnlineTime());
            stmt.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Speichern des Supporters: " + e.getMessage());
        }
    }

    public Supporter getSupporter(UUID playerUUID) {
        String sql = "SELECT * FROM supporters WHERE player_uuid = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, playerUUID.toString());
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return resultSetToSupporter(rs);
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Laden des Supporters: " + e.getMessage());
        }

        return null;
    }

    public List<Supporter> getSupportersForCode(String code) {
        List<Supporter> supporters = new ArrayList<>();
        String sql = "SELECT * FROM supporters WHERE supported_code = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, code);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                supporters.add(resultSetToSupporter(rs));
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Laden der Supporter: " + e.getMessage());
        }

        return supporters;
    }

    public int getSupporterCount(String code) {
        String sql = "SELECT COUNT(*) FROM supporters WHERE supported_code = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, code);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Zählen der Supporter: " + e.getMessage());
        }

        return 0;
    }

    private Supporter resultSetToSupporter(ResultSet rs) throws SQLException {
        Supporter supporter = new Supporter(
            UUID.fromString(rs.getString("player_uuid")),
            rs.getString("player_name")
        );
        supporter.setSupportedCode(rs.getString("supported_code"));
        supporter.setActivatedAt(rs.getLong("activated_at"));
        supporter.setLastRenewal(rs.getLong("last_renewal"));
        supporter.setTotalOnlineTime(rs.getLong("total_online_time"));
        return supporter;
    }

    // ========================================
    //    Rang-Preis Methoden
    // ========================================

    public void setRankPrice(String rank, int priceCents, Double percentage) {
        String sql = "MERGE INTO rank_prices (rank_name, price_cents, percentage) VALUES (?, ?, ?)";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, rank.toLowerCase());
            stmt.setInt(2, priceCents);
            if (percentage != null) {
                stmt.setDouble(3, percentage);
            } else {
                stmt.setNull(3, Types.DOUBLE);
            }
            stmt.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Setzen des Rang-Preises: " + e.getMessage());
        }
    }

    public void removeRankPrice(String rank) {
        String sql = "DELETE FROM rank_prices WHERE rank_name = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, rank.toLowerCase());
            stmt.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Entfernen des Rang-Preises: " + e.getMessage());
        }
    }

    public Map<String, int[]> getAllRankPrices() {
        Map<String, int[]> prices = new HashMap<>();
        String sql = "SELECT rank_name, price_cents, percentage FROM rank_prices";

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                String rank = rs.getString("rank_name");
                int price = rs.getInt("price_cents");
                double percentage = rs.getDouble("percentage");
                prices.put(rank, new int[]{price, (int)(percentage * 100)});
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Laden der Rang-Preise: " + e.getMessage());
        }

        return prices;
    }

    public int getRankPrice(String rank) {
        // Erst in der Datenbank suchen
        String sql = "SELECT price_cents FROM rank_prices WHERE rank_name = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, rank.toLowerCase());
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getInt("price_cents");
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Laden des Rang-Preises: " + e.getMessage());
        }

        // Fallback auf Config
        return plugin.getConfig().getInt("rank-rewards.prices." + rank.toLowerCase(), 0);
    }

    public double getRankPercentage(String rank) {
        // Erst in der Datenbank suchen
        String sql = "SELECT percentage FROM rank_prices WHERE rank_name = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, rank.toLowerCase());
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                double percentage = rs.getDouble("percentage");
                if (!rs.wasNull()) {
                    return percentage;
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Laden des Rang-Prozentsatzes: " + e.getMessage());
        }

        // Fallback auf Config
        return plugin.getConfig().getDouble("rank-rewards.percentages." + rank.toLowerCase(),
                plugin.getConfig().getDouble("rank-rewards.default-percentage", 5.0));
    }

    // ========================================
    //    Earnings History Methoden
    // ========================================

    public void logEarnings(String creatorCode, long amountCents, String source, UUID sourcePlayer) {
        String sql = "INSERT INTO earnings_history (creator_code, amount_cents, source, source_player, timestamp) VALUES (?, ?, ?, ?, ?)";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, creatorCode);
            stmt.setLong(2, amountCents);
            stmt.setString(3, source);
            stmt.setString(4, sourcePlayer != null ? sourcePlayer.toString() : null);
            stmt.setLong(5, System.currentTimeMillis());
            stmt.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Fehler beim Protokollieren der Einnahmen: " + e.getMessage());
        }
    }
}

