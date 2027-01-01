import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;

/**
 * Local test-database helper used instead of psql (run as a single-file program with the JDBC driver on the classpath).
 *
 *   create DATABASE script.sql...   create a NEW database and run each script in its own transaction
 *   run    DATABASE script.sql...   run scripts on an existing test database
 *   query  DATABASE "SELECT ..."    print a result
 *
 * It only talks to the isolated server on 127.0.0.1:5544 and never drops a database.
 */
public class LocalDb {
    private static final String SERVER = "jdbc:postgresql://127.0.0.1:5544/";

    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            throw new IllegalArgumentException("Usage: create|run|query DATABASE script.sql...|SQL");
        }
        String database = args[1];
        if (!database.matches("maintenix_[a-z0-9_]+")) {
            throw new IllegalArgumentException("Only isolated databases named maintenix_* are allowed");
        }
        if ("create".equals(args[0])) {
            try (Connection c = open("postgres"); Statement s = c.createStatement()) {
                s.execute("CREATE DATABASE " + database + " WITH TEMPLATE template0");
            }
        }
        try (Connection c = open(database); Statement s = c.createStatement()) {
            if ("query".equals(args[0])) {
                try (ResultSet r = s.executeQuery(args[2])) {
                    print(r);
                }
                return;
            }
            c.setAutoCommit(false);
            for (int i = 2; i < args.length; i++) {
                s.execute(Files.readString(Path.of(args[i])));
                c.commit();
                System.out.println("applied " + args[i]);
            }
        }
    }

    private static Connection open(String database) throws Exception {
        return DriverManager.getConnection(SERVER + database, "postgres", "local-only");
    }

    private static void print(ResultSet r) throws Exception {
        ResultSetMetaData m = r.getMetaData();
        while (r.next()) {
            StringBuilder line = new StringBuilder();
            for (int i = 1; i <= m.getColumnCount(); i++) {
                line.append(i == 1 ? "" : " | ").append(r.getString(i));
            }
            System.out.println(line);
        }
    }
}
