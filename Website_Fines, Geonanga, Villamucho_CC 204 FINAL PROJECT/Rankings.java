//   Rankings.java
//   The whole backend in one file:
//   1. load the 50 teams (all 0-0 at the start) from teams.txt
//   2. rank them using the tie-break rules
//   3. turn the ranked list into JSON
//   4. run a web server with these addresses:
//        GET  /api/rankings   the teams in the order you ask for, like /api/rankings?sort=wins
//                             (used by index.html, leaderboard.html and admin.html)
//        POST /api/rename     rename one team
//        POST /api/game       record the result of one game
//        POST /api/reset      set every team back to 0-0 (names stay)
//   Sorting used: Java's built-in List.sort(), which uses TimSort (a mix of merge sort
//   and insertion sort). We did not write the sorting steps. We only wrote the
//   comparison rules (compareTeams) that tell Java which of two teams goes first.
//   The details are at rankTeams below.
//
//   Everything is saved to teams.txt, so nothing is lost when the program stops.

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;   // Java's built-in web server
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Rankings {

    private static final int TEAM_COUNT = 50;

    // The save file. It is created in the folder where you run the program.
    private static final Path DATA_FILE = Paths.get("teams.txt");

    // A copy of teams.txt is kept here when teams.txt has a problem.
    private static final Path BACKUP_FILE = Paths.get("teams.bak.txt");

    // The one list of teams that the whole program shares.
    private static List<Team> teams = new ArrayList<>();

    // ------------------------------------------------------------
    // Creating, saving, and loading teams
    // ------------------------------------------------------------

    // The 50 starting team names, in ID order (Team 1 gets the first name, and so on).
    // They are used on the first run, or when teams.txt is deleted.
    private static final String[] DEFAULT_NAMES = {
            "Team Fines", "Team Atando", "Team Geonanga", "Team Sabale", "Team Rosal",
            "Team Catamin", "Team Villamucho", "Team Mantac", "Team Sales", "Team Agulto",
            "Mercury Drugstore", "Rose Pharmacy", "Grace Pharmacy", "Charles Pharmacy", "Adi Pharmacy",
            "Jenila Pharmacy", "Darel Pharmacy", "JD's Drugstore", "Buboy's Drugstore", "Basta Drugstore",
            "7/11", "24/7", "11/11", "12/51", "10/10",
            "Bong Bong Marcos", "Leni Robredo", "Rodrigo Duterte", "Donald Trump", "Manny Paquiao",
            "Nagkaon ka na lab?", "Sori ky saba gd ni sila ba :(", "aymisyu...", "mwuah <3", "No to pax silica",
            "Team 36", "Team 37", "Team 38", "Team 39", "Team 40",
            "Team 41", "Team 42", "Team 43", "Team 44", "Team 45",
            "Team 46", "Team 47", "Team 48", "Team 49", "Team 50"
    };

    // 50 brand new teams with the names above, all with no wins and no losses.
    public static List<Team> createDefaultTeams() {
        List<Team> list = new ArrayList<>();

        for (int i = 1; i <= TEAM_COUNT; i++) {
            list.add(new Team(i, DEFAULT_NAMES[i - 1]));
        }

        return list;
    }

    // Writes every team to teams.txt, one line per team.
    // The parts of a line are separated by a tab character (\t).
    // "synchronized" means only one request can use this method at a time,
    // so two requests can never write the file at the same moment.
    private static synchronized void saveTeams() {
        List<String> lines = new ArrayList<>();

        for (Team t : teams) {
            lines.add(t.getId() + "\t" + t.getName() + "\t" + t.getWins()
                    + "\t" + t.getLosses() + "\t" + t.getPointsFor()
                    + "\t" + t.getPointsAgainst());
        }

        try {
            Files.write(DATA_FILE, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.out.println("Could not save teams.txt: " + e.getMessage());
        }
    }

    // Reads teams.txt. On the very first run the file does not exist yet, so we
    // start with the 50 default teams.
    //
    // The file is checked carefully, because people edit it by hand:
    //   - blank lines and an invisible "BOM" mark at the start are ignored
    //   - every line must have 6 parts separated by TABS (not spaces)
    //   - the IDs must be the numbers 1 to 50, each one used once
    // If anything is wrong we do NOT silently throw the file away. We print what
    // is wrong, save a copy as teams.bak.txt, and start with the default teams.
    private static List<Team> loadTeams() {
        if (!Files.exists(DATA_FILE)) {
            return createDefaultTeams();
        }

        try {
            List<Team> loaded = new ArrayList<>();
            Set<Integer> seenIds = new HashSet<>();   // remembers which IDs we already saw
            int lineNumber = 0;

            for (String line : Files.readAllLines(DATA_FILE, StandardCharsets.UTF_8)) {
                lineNumber++;

                // Some editors put an invisible BOM character at the very start of a file.
                if (lineNumber == 1 && line.startsWith("\uFEFF")) {
                    line = line.substring(1);
                }

                if (line.trim().isEmpty()) {
                    continue;   // skip blank lines
                }

                String[] p = line.split("\t", -1);   // cut at every tab (-1 keeps empty parts)
                if (p.length != 6) {
                    throw new IllegalArgumentException("line " + lineNumber
                            + " must have 6 parts separated by tabs (id, name, wins, losses, points for, points against)");
                }

                int id, wins, losses, pointsFor, pointsAgainst;
                try {
                    id = Integer.parseInt(p[0].trim());
                    wins = Integer.parseInt(p[2].trim());
                    losses = Integer.parseInt(p[3].trim());
                    pointsFor = Integer.parseInt(p[4].trim());
                    pointsAgainst = Integer.parseInt(p[5].trim());
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("line " + lineNumber + " has a number that is not a whole number");
                }

                String name = p[1].trim();

                if (id < 1 || id > TEAM_COUNT) {
                    throw new IllegalArgumentException("line " + lineNumber + " has an ID outside 1 to " + TEAM_COUNT);
                }
                if (!seenIds.add(id)) {   // add() gives false when the ID was already there
                    throw new IllegalArgumentException("line " + lineNumber + " repeats ID " + id);
                }
                if (name.isEmpty() || name.length() > 30) {
                    throw new IllegalArgumentException("line " + lineNumber + " needs a team name of 1 to 30 characters");
                }
                if (wins < 0 || losses < 0 || pointsFor < 0 || pointsAgainst < 0) {
                    throw new IllegalArgumentException("line " + lineNumber + " has a negative number");
                }

                loaded.add(new Team(id, name, wins, losses, pointsFor, pointsAgainst));
            }

            if (loaded.size() != TEAM_COUNT) {
                throw new IllegalArgumentException("it has " + loaded.size() + " teams, but it needs " + TEAM_COUNT);
            }

            loaded.sort(Comparator.comparingInt(Team::getId));   // keep Team 1 to Team 50 in order
            return loaded;

        } catch (MalformedInputException e) {
            // The file contains letters that are not saved as UTF-8 (for example saved as "ANSI").
            return useDefaultsBecause("the file is not saved as UTF-8");
        } catch (IOException | RuntimeException e) {
            return useDefaultsBecause(e.getMessage());
        }
    }

    // Called when teams.txt cannot be used. Keeps a copy of the file so nothing is lost,
    // because the program saves the default teams over teams.txt right after this.
    private static List<Team> useDefaultsBecause(String problem) {
        System.out.println("teams.txt has a problem: " + problem + ".");

        try {
            Files.copy(DATA_FILE, BACKUP_FILE, StandardCopyOption.REPLACE_EXISTING);
            System.out.println("Your file was saved as " + BACKUP_FILE + ". Fix it there, rename it to teams.txt, and restart.");
        } catch (IOException e) {
            System.out.println("Could not save a copy of the file: " + e.getMessage());
        }

        System.out.println("Starting with the default teams for now.");
        return createDefaultTeams();
    }

    // Finds a team by its id, or complains if there is no such team.
    private static Team findTeam(int id) {
        for (Team t : teams) {
            if (t.getId() == id) {
                return t;
            }
        }
        throw new IllegalArgumentException("Team was not found.");
    }

/*
   The tie-break rules (the Comparator)

   Decides which of two teams ranks higher.
   negative number -> team a comes first
   positive number -> team b comes first

   Integer.compare(x, y) gives a negative number when x is smaller than y.
   For "more is better" rules we swap the order: compare(b, a), so the
   team with the BIGGER value ends up first.
*/
    public static int compareTeams(Team a, Team b) {

        // Rule 1: most wins ranks higher.
        if (a.getWins() != b.getWins()) {
            return Integer.compare(b.getWins(), a.getWins());
        }

        // Rule 2: tied on wins, so the team with FEWER losses ranks higher.
        if (a.getLosses() != b.getLosses()) {
            return Integer.compare(a.getLosses(), b.getLosses());
        }

        // Rule 3: still tied, so the team with MORE points scored ranks higher.
        if (a.getPointsFor() != b.getPointsFor()) {
            return Integer.compare(b.getPointsFor(), a.getPointsFor());
        }

        // Rule 4: TIED PA RIN NGANI, so the HIGHER point difference ranks higher.
        if (a.getPointDifference() != b.getPointDifference()) {
            return Integer.compare(b.getPointDifference(), a.getPointDifference());
        }

        // Rule 5: last resort, alphabetical by name (A to Z).
        // At the start every team is 0-0, so this is what orders them.
        int byName = a.getName().compareToIgnoreCase(b.getName());
        if (byName != 0) {
            return byName;
        }

        // Rule 6: two teams can share the same name (the user chooses names)
        return Integer.compare(a.getId(), b.getId());
    }

    // Returns a NEW list sorted from best team to worst team.
    //
    // SORTING USED: Java's built-in List.sort(), which uses TimSort
    // (a mix of merge sort and insertion sort). For our 50 teams it works like this:
    //   1. Java cuts the list into two groups of about 25 teams.
    //   2. It puts each group in order with insertion sort
    //      (like sorting playing cards in your hand: pick up the next card
    //      and slide it left until it fits).
    //   3. It merges the two ordered groups into one ordered list.
    // We never write those steps ourselves. We only give Java the comparison
    // rules (compareTeams), which answer: "between team a and team b, who goes first?"
    // The sort is stable, which means teams that are exactly equal keep their order.
    // (That never matters here, because the last tie-break rule is the ID.)
    public static List<Team> rankTeams(List<Team> list) {
        List<Team> ranked = new ArrayList<>(list);   // copy, so the original stays untouched
        ranked.sort(Rankings::compareTeams);          // sort using our rules above
        return ranked;
    }

    // Returns a NEW list sorted by ONE chosen value first (for example "most losses").
    // If two teams are equal on that value, the normal rules above break the tie,
    // so the order is always the same.
    // It uses the same built-in sort (TimSort) as rankTeams. "thenComparing" means:
    // compare by mainSort first, and only if that is a tie, use compareTeams.
    private static List<Team> rankBy(Comparator<Team> mainSort) {
        List<Team> sorted = new ArrayList<>(teams);
        sorted.sort(mainSort.thenComparing(Rankings::compareTeams));
        return sorted;
    }

    // Returns the teams in the order the website asked for.
    // The website sends one of these words: id, wins, losses, pointsFor,
    // pointsAgainst, pointDifference, name. Anything else gives the official ranking.
    // For "most ..." choices we compare b with a (swapped), so the BIGGER number comes first.
    private static List<Team> sortTeams(String sort) {
        switch (sort) {
            case "id":
                List<Team> byId = new ArrayList<>(teams);
                byId.sort(Comparator.comparingInt(Team::getId));   // Team 1 to Team 50
                return byId;
            case "wins":
                return rankBy((a, b) -> Integer.compare(b.getWins(), a.getWins()));
            case "losses":
                return rankBy((a, b) -> Integer.compare(b.getLosses(), a.getLosses()));
            case "pointsFor":
                return rankBy((a, b) -> Integer.compare(b.getPointsFor(), a.getPointsFor()));
            case "pointsAgainst":
                return rankBy((a, b) -> Integer.compare(b.getPointsAgainst(), a.getPointsAgainst()));
            case "pointDifference":
                return rankBy((a, b) -> Integer.compare(b.getPointDifference(), a.getPointDifference()));
            case "name":
                List<Team> byName = new ArrayList<>(teams);
                // A to Z. If two teams share a name, the lower ID goes first.
                byName.sort(Comparator.comparing(Team::getName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparingInt(Team::getId));
                return byName;
            default:
                return rankTeams(teams);   // the official ranking (all the tie-break rules)
        }
    }

    // ------------------------------------------------------------
    // Convert to JSON
    // ------------------------------------------------------------

    // JSON is plain text that JavaScript understands. The result looks like:
    // [{"id":23,"rank":1,"name":"Team 23","wins":10,...},{"id":46,...}]
    // "rank" is the team's place in the OFFICIAL ranking, whatever order the list is in.
    public static String toJson(List<Team> list, Map<Integer, Integer> ranks) {
        StringBuilder json = new StringBuilder();   // StringBuilder builds long text efficiently
        json.append("[");

        for (int i = 0; i < list.size(); i++) {
            Team t = list.get(i);

            if (i > 0) {
                json.append(",");   // a comma between teams, but not before the first one
            }

            json.append("{")
                .append("\"id\":").append(t.getId()).append(",")
                .append("\"rank\":").append(ranks.get(t.getId())).append(",")
                .append("\"name\":\"").append(escapeJson(t.getName())).append("\",")
                .append("\"wins\":").append(t.getWins()).append(",")
                .append("\"losses\":").append(t.getLosses()).append(",")
                .append("\"pointsFor\":").append(t.getPointsFor()).append(",")
                .append("\"pointsAgainst\":").append(t.getPointsAgainst()).append(",")
                .append("\"pointDifference\":").append(t.getPointDifference())
                .append("}");
        }

        json.append("]");
        return json.toString();
    }

    // Quotes and backslashes inside a name would break the JSON text,
    // so we put a backslash in front of them.
    private static String escapeJson(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    // The teams as JSON text in the chosen order, ready to send to the browser.
    private static synchronized String getRankedJson(String sort) {
        // Work out every team's official rank first (1 is the best team).
        List<Team> official = rankTeams(teams);
        Map<Integer, Integer> ranks = new HashMap<>();
        for (int i = 0; i < official.size(); i++) {
            ranks.put(official.get(i).getId(), i + 1);
        }

        return toJson(sortTeams(sort), ranks);
    }

    // ------------------------------------------------------------
    // What the admin can do
    // ------------------------------------------------------------

    // Each action receives the form data the browser sent, like {id=5, name=Lions}.
    // If something is wrong it throws an IllegalArgumentException with a message
    // that the admin page shows on screen.

    private static synchronized void renameTeam(Map<String, String> form) {
        Team team = findTeam(readInt(form, "id"));

        // Remove tabs and line breaks, because our save file uses them as separators.
        String name = form.getOrDefault("name", "").replaceAll("[\\t\\r\\n]+", " ").trim();

        if (name.isEmpty()) {
            throw new IllegalArgumentException("The team name cannot be empty.");
        }
        if (name.length() > 30) {
            throw new IllegalArgumentException("The team name can have at most 30 characters.");
        }

        team.setName(name);
        saveTeams();
    }

    private static synchronized void recordGame(Map<String, String> form) {
        Team a = findTeam(readInt(form, "teamA"));
        Team b = findTeam(readInt(form, "teamB"));
        int scoreA = readInt(form, "scoreA");
        int scoreB = readInt(form, "scoreB");

        if (a == b) {
            throw new IllegalArgumentException("Pick two different teams.");
        }
        if (scoreA < 0 || scoreB < 0 || scoreA > 9999 || scoreB > 9999) {
            throw new IllegalArgumentException("Scores must be between 0 and 9999.");
        }
        if (scoreA == scoreB) {
            throw new IllegalArgumentException("A game cannot end in a tie. One team must score more.");
        }

        // Each team records its own score and the other team's score.
        // The team with the higher score gets a win, the other gets a loss.
        a.recordGame(scoreA, scoreB);
        b.recordGame(scoreB, scoreA);
        saveTeams();
    }

    private static synchronized void resetResults(Map<String, String> form) {
        for (Team t : teams) {
            t.resetResults();
        }
        saveTeams();
    }

    // ------------------------------------------------------------
    // Reading what the browser sends
    // ------------------------------------------------------------

    // The browser sends data like:  id=5&name=Red%20Lions
    // This turns it into a Map: {id=5, name=Red Lions}
    private static Map<String, String> parseForm(String body) {
        Map<String, String> form = new HashMap<>();

        if (body.isEmpty()) {
            return form;
        }

        for (String pair : body.split("&")) {
            int equals = pair.indexOf('=');
            if (equals < 0) {
                continue;   // skip anything that is not key=value
            }

            // URLDecoder turns %20 and + back into spaces, and so on.
            String key = URLDecoder.decode(pair.substring(0, equals), StandardCharsets.UTF_8);
            String value = URLDecoder.decode(pair.substring(equals + 1), StandardCharsets.UTF_8);
            form.put(key, value);
        }

        return form;
    }

    // Gets one whole number from the form, or complains if it is missing or not a number.
    private static int readInt(Map<String, String> form, String key) {
        String value = form.get(key);

        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Please fill in: " + key);
        }

        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Please enter a whole number damnmit!");
        }
    }

    // ------------------------------------------------------------
    // The web server
    // ------------------------------------------------------------

    // A small "recipe" type: something that takes the form data and does a job.
    // It lets us reuse the same POST handling code for rename, game, and reset.
    interface FormAction {
        void run(Map<String, String> form);
    }

    // Sends one response back to the browser.
    private static void send(HttpExchange exchange, int status, String contentType, String text)
            throws IOException {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set("Content-Type", contentType);

        // Without these lines the browser blocks our pages from talking to the server
        // (this rule is called CORS). The * means "any page may use it".
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");

        if (body.length == 0) {
            exchange.sendResponseHeaders(status, -1);   // -1 means "no body"
        } else {
            exchange.sendResponseHeaders(status, body.length);
            // try-with-resources closes the stream for us when we finish writing.
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        }
        exchange.close();
    }

    // Shared code for every POST address: check the method, read the form,
    // run the action, and answer "OK" or an error message.
    private static void handlePost(HttpExchange exchange, FormAction action) throws IOException {
        String method = exchange.getRequestMethod();

        if (method.equals("OPTIONS")) {            // the browser sometimes asks permission first
            send(exchange, 200, "text/plain; charset=UTF-8", "");
            return;
        }
        if (!method.equals("POST")) {
            send(exchange, 405, "text/plain; charset=UTF-8", "Use POST for this address.");
            return;
        }

        try {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            action.run(parseForm(body));
            send(exchange, 200, "text/plain; charset=UTF-8", "OK");
        } catch (IllegalArgumentException e) {
            send(exchange, 400, "text/plain; charset=UTF-8", e.getMessage());   // 400 means "bad request"
        }
    }

    // Starts a server on port 8080 and connects each address to its job.
    public static void startServer() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        server.createContext("/api/rankings", exchange -> {
            // The address can end with ?sort=wins. With no ?sort= we send the official ranking.
            String query = exchange.getRequestURI().getRawQuery();
            String sort = parseForm(query == null ? "" : query).getOrDefault("sort", "rank");

            send(exchange, 200, "application/json; charset=UTF-8", getRankedJson(sort));
        });

        server.createContext("/api/rename", exchange -> handlePost(exchange, Rankings::renameTeam));
        server.createContext("/api/game",   exchange -> handlePost(exchange, Rankings::recordGame));
        server.createContext("/api/reset",  exchange -> handlePost(exchange, Rankings::resetResults));

        server.start();
    }

    // ------------------------------------------------------------
    // main: where the program starts
    // ------------------------------------------------------------

    public static void main(String[] args) throws IOException {
        teams = loadTeams();   // from teams.txt, or 50 fresh teams on the first run
        saveTeams();           // makes sure teams.txt exists

        startServer();

        System.out.println(teams.size() + " teams loaded.");
        System.out.println("Rankings: http://localhost:8080/api/rankings");
        System.out.println("Open index.html for the rankings and admin.html for the admin page.");
        System.out.println("Press Ctrl+C to stop.");
    }
}
