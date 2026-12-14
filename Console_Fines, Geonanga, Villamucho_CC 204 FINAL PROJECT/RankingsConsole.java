/*
   What this program can do:
      - show all 50 teams
      - rename a team
      - show the rankings (by wins, losses, points for, points against, point difference)
      - show the top 3 leaderboard
      - record the result of a game
      - start over (set every team back to 0-0)
   
   Sorting used:
      Java's built-in sort, List.sort(), which uses TimSort (a mix of
      merge sort and insertion sort). I did not write the sorting steps.
      I only wrote the comparison rules (compareTeams) that tell Java
      which of two teams goes first. The details are at rankTeams below.
   
   Everything is saved to teams.txt.
   Team.java must be in the same folder as this file.
*/

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Scanner;

public class RankingsConsole {

    private static final int TEAM_COUNT = 50;

    // The save file. It is created in the folder where the program runs.
    private static final Path DATA_FILE = Paths.get("teams.txt");

    // The one list of teams that the whole program shares.
    private static List<Team> teams = new ArrayList<>();

    // The Scanner reads what the user types on the keyboard.
    private static final Scanner keyboard = new Scanner(System.in);

    // A line of dashes used to draw the tables.
    private static final String TABLE_LINE =
            "---------------------------------------------------------------------------";

    // 50 brand new teams named Team 01 ... Team 50, all with no wins and no losses.
    public static List<Team> createDefaultTeams() {
        List<Team> list = new ArrayList<>();

        for (int i = 1; i <= TEAM_COUNT; i++) {
            list.add(new Team(i, String.format("Team %02d", i)));
        }

        return list;
    }

    // Writes every team to teams.txt, one line per team.
    // The parts of a line are separated by a tab character (\t).
    private static void saveTeams() {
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

    // Reads teams.txt. If the file does not exist yet (first run), or looks broken, we start fresh with 50 new teams.
    private static List<Team> loadTeams() {
        if (!Files.exists(DATA_FILE)) {
            return createDefaultTeams();
        }

        try {
            List<Team> loaded = new ArrayList<>();

            for (String line : Files.readAllLines(DATA_FILE, StandardCharsets.UTF_8)) {
                String[] p = line.split("\t");   // cut the line at every tab
                loaded.add(new Team(
                        Integer.parseInt(p[0]), p[1],
                        Integer.parseInt(p[2]), Integer.parseInt(p[3]),
                        Integer.parseInt(p[4]), Integer.parseInt(p[5])));
            }

            if (loaded.size() != TEAM_COUNT) {
                return createDefaultTeams();
            }
            return loaded;

        } catch (IOException | RuntimeException e) {
            System.out.println("teams.txt could not be read, starting fresh.");
            return createDefaultTeams();
        }
    }

    // Finds a team by its id. Returns null when there is no such team, so the menus can print "Team was not found."
    private static Team findTeam(int id) {
        for (Team t : teams) {
            if (t.getId() == id) {
                return t;
            }
        }
        return null;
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
        int byName = a.getName().compareToIgnoreCase(b.getName());
        if (byName != 0) {
            return byName;
        }

        // Rule 6: two teams can share the same name (the user chooses names)
        return Integer.compare(a.getId(), b.getId());
    }

/*
    Returns a NEW list sorted from best team to worst team using all the rules above.
   
    SORTING USED: Java's built-in List.sort(), which uses TimSort
    (a mix of merge sort and insertion sort). For our 50 teams it works like this:
      1. Java cuts the list into two groups of about 25 teams.
      2. It puts each group in order with insertion sort (like sorting playing cards in your hand: pick up the next card and slide it left until it fits).
      3. It merges the two ordered groups into one ordered list.
      
    I never wrote those steps myself. I only gave Java the comparison
    rules (compareTeams), which answer: "between team a and team b, who goes first?"
    The sort is stable, which means teams that are exactly equal keep their order.
    (That never matters here, because the last tie-break rule is the ID.)
*/

    public static List<Team> rankTeams(List<Team> list) {
        List<Team> ranked = new ArrayList<>(list);   // copy, so the original stays untouched
        ranked.sort(RankingsConsole::compareTeams);
        return ranked;
    }

/*
    Returns a NEW list sorted by ONE chosen value first (for example "most losses").
    If two teams are equal on that value, the normal rules above break the tie, so the order is always the same.
    It uses the same built-in sort (TimSort) as rankTeams. "thenComparing" means: compare by mainSort first, and only if that is a tie, use compareTeams.
*/

    private static List<Team> rankBy(Comparator<Team> mainSort) {
        List<Team> ranked = new ArrayList<>(teams);
        ranked.sort(mainSort.thenComparing(RankingsConsole::compareTeams));
        return ranked;
    }

    // Reading what the user types :)
    
    // Prints a question and returns the whole line the user typed.
    private static String readLine(String question) {
        System.out.print(question);

        // If there is no more input (for example the window was closed), stop the program.
        if (!keyboard.hasNextLine()) {
            System.out.println();
            System.out.println("No more input. SAYONARA!");
            System.exit(0);
        }

        return keyboard.nextLine();
    }

    // Prints a question and keeps asking until the user types a whole number.
    private static int readInt(String question) {
        while (true) {
            String text = readLine(question).trim();

            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a whole number damnmit!");
            }
        }
    }
    
    // Showing teams ^_^

    // Shows +12 for positive numbers, and -5 or 0 as they are.
    private static String signed(int number) {
        return number > 0 ? "+" + number : String.valueOf(number);
    }

    // Prints a list of teams as a table.
    // showRank = true adds a Rank column (1, 2, 3 ... in the order of the list).
    private static void printTable(List<Team> list, boolean showRank) {
        System.out.println(TABLE_LINE);
        System.out.printf("%-5s %-4s %-30s %4s %4s %7s %7s %7s%n",
                showRank ? "Rank" : "", "ID", "Team", "W", "L", "PF", "PA", "Diff");
        System.out.println(TABLE_LINE);

        int position = 1;
        for (Team t : list) {
            System.out.printf("%-5s %-4d %-30s %4d %4d %7d %7d %7s%n",
                    showRank ? String.valueOf(position) : "",
                    t.getId(), t.getName(), t.getWins(), t.getLosses(),
                    t.getPointsFor(), t.getPointsAgainst(), signed(t.getPointDifference()));
            position++;
        }

        System.out.println(TABLE_LINE);
        System.out.println("W wins, L losses, PF points for, PA points against, Diff point difference.");
        System.out.println();
    }

    // Prints a note when nobody has played yet, because then every team is 0-0 and the list is only in A to Z order.
    private static void printNoGamesNote() {
        int gamesPlayed = 0;
        for (Team t : teams) {
            gamesPlayed += t.getWins() + t.getLosses();
        }

        if (gamesPlayed == 0) {
            System.out.println("No games have been played yet. Teams are listed A to Z until results are recorded.");
        }
    }

    // The menus (WOWOWIN!)

    // Main menu: the first screen. Repeats until the user chooses Exit.
    private static void mainMenu() {
        while (true) {




            System.out.println();
            System.out.println("    ____                    __              ");
            System.out.println("     /    _   _ _  _  _/   /__)_   / '  _  _");
            System.out.println("    (()(// /)(///)(-/)/   / ( (//)/(//)(/_) ");
            System.out.println("                                      _/    ");
            System.out.println("1. View all teams");
            System.out.println("2. Exit");
            System.out.println();

            int choice = readInt("Choose an option: ");

            if (choice == 1) {
                teamsMenu();
            } else if (choice == 2) {
               System.out.println("    ____                 ");
               System.out.println("     /  / _   /  (__/   |");
               System.out.println("    (  /)(//)/(   / ()(/.");
               
               return;   // leaving mainMenu ends the program
            } else {
                System.out.println("Please enter 1 or 2.");
            }
        }
    }

    // Shows all teams from Team 1 to Team 50, then the 5 choices.
    // The table is shown again after every action, so the user always sees the latest data.
    private static void teamsMenu() {
        while (true) {
            // Sort a copy by ID number, so the list always goes from team 1 to team 50.
            List<Team> byId = new ArrayList<>(teams);
            byId.sort(Comparator.comparingInt(Team::getId));

            System.out.println();
            System.out.println("  _      ____         ");
            System.out.println(" /_| //   /  _ _ _   _");
            System.out.println("(  |((   (  (-(///)_) ");
            printTable(byId, false);

            System.out.println("1. Rename teams");
            System.out.println("2. View rankings");
            System.out.println("3. Record a game");
            System.out.println("4. Start over");
            System.out.println("5. Go back");
            System.out.println();

            int choice = readInt("Choose an option: ");

            switch (choice) {
                case 1:
                    renameTeam();
                    break;
                case 2:
                    rankingsMenu();
                    break;
                case 3:
                    recordGame();
                    break;
                case 4:
                    startOver();
                    break;
                case 5:
                    return;   // go back to the main menu
                default:
                    System.out.println("1 to 5 lang ngani!");
            }
        }
    }

    // The ranking menu: the user picks how the teams are ranked.
    private static void rankingsMenu() {
        while (true) {
            System.out.println();
            System.out.println("                 __              ");
            System.out.println("    (  /'_      /__)_   / '  _  _");
            System.out.println("    |_//(-((/  / ( (//)/(//)(/_) ");
            System.out.println("                           _/    ");
            System.out.println("1. Most wins");
            System.out.println("2. Most losses");
            System.out.println("3. Most points for");
            System.out.println("4. Most points against");
            System.out.println("5. Most points difference");
            System.out.println("6. Leaderboard");
            System.out.println("7. Go back");
            System.out.println();

            int choice = readInt("Choose an option: ");
            
            switch (choice) {
                case 1:
                    // Compare b with a (swapped), so the BIGGER number comes first.
                    showRanking("TEAMS WITH THE MOST WINS",
                            (a, b) -> Integer.compare(b.getWins(), a.getWins()));
                    break;
                case 2:
                    showRanking("TEAMS WITH THE MOST LOSSES",
                            (a, b) -> Integer.compare(b.getLosses(), a.getLosses()));
                    break;
                case 3:
                    showRanking("TEAMS WITH THE MOST POINTS FOR",
                            (a, b) -> Integer.compare(b.getPointsFor(), a.getPointsFor()));
                    break;
                case 4:
                    showRanking("TEAMS WITH THE MOST POINTS AGAINST",
                            (a, b) -> Integer.compare(b.getPointsAgainst(), a.getPointsAgainst()));
                    break;
                case 5:
                    showRanking("TEAMS WITH THE MOST POINT DIFFERENCE",
                            (a, b) -> Integer.compare(b.getPointDifference(), a.getPointDifference()));
                    break;
                case 6:
                    showLeaderboard();
                    break;
                case 7:
                    return;   // go back to the teams menu
                default:
                    System.out.println("Invalid choice. Please enter a number from 1 to 7.");
            }
        }
    }

    // Prints all 50 teams sorted by the chosen value (most to least).
    private static void showRanking(String title, Comparator<Team> mainSort) {
        System.out.println();
        System.out.println("===== " + title + " =====");
        printTable(rankBy(mainSort), true);
        printNoGamesNote();
    }

    // Prints the top 3 teams with their total wins, ID, and full record.
    private static void showLeaderboard() {
        List<Team> ranked = rankTeams(teams);   // best team first, using all the tie-break rules

        System.out.println();
        System.out.println("*\\(^O^)/* || LEADERBOARD: TOP 3 TEAMS || *\\(^O^)/*");

        for (int i = 0; i < 3 && i < ranked.size(); i++) {
            Team t = ranked.get(i);

            System.out.println();
            System.out.println("#" + (i + 1) + "  " + t.getName() + "   (ID #" + t.getId() + ")");
            System.out.println("    Total wins:       " + t.getWins());
            System.out.println("    Losses:           " + t.getLosses());
            System.out.println("    Points for:       " + t.getPointsFor());
            System.out.println("    Points against:   " + t.getPointsAgainst());
            System.out.println("    Point difference: " + signed(t.getPointDifference()));
        }

        System.out.println();
        printNoGamesNote();
    }

    // What the user can change :]

    // Rename a team: ask for the ID number, then for the new name.
    private static void renameTeam() {
        System.out.println();
        int id = readInt("Enter the ID # of the team to change name: ");
        Team team = findTeam(id);

        if (team == null) {
            System.out.println("Team was not found.");
            return;   // go back to the teams menu
        }

        String name = readLine("Change name from " + team.getName() + " into: ");

        // Remove tabs and line breaks, because our save file uses tabs as separators.
        name = name.replaceAll("[\\t\\r\\n]+", " ").trim();

        if (name.isEmpty()) {
            System.out.println("The team name cannot be empty. The name was not changed.");
            return;
        }
        if (name.length() > 30) {
            System.out.println("The team name can have at most 30 characters. The name was not changed.");
            return;
        }

        team.setName(name);
        saveTeams();
        System.out.println("Team " + team.getId() + " is now called \"" + name + "\".");
    }

    // Record the result of one game between two teams.
    private static void recordGame() {
        System.out.println();

        int idA = readInt("Enter the ID # of Team A: ");
        Team a = findTeam(idA);
        if (a == null) {
            System.out.println("Team was not found.");
            return;
        }

        int idB = readInt("Enter the ID # of Team B: ");
        Team b = findTeam(idB);
        if (b == null) {
            System.out.println("Team was not found.");
            return;
        }

        if (a == b) {
            System.out.println("Pick two different teams.");
            return;
        }

        int scoreA = readInt("Enter the score of " + a.getName() + ": ");
        int scoreB = readInt("Enter the score of " + b.getName() + ": ");

        if (scoreA < 0 || scoreB < 0 || scoreA > 9999 || scoreB > 9999) {
            System.out.println("Scores must be between 0 and 9999. The game was not saved.");
            return;
        }
        if (scoreA == scoreB) {
            System.out.println("A game cannot end in a tie. One team must score more. The game was not saved.");
            return;
        }

        // Each team records its own score and the other team's score.
        // The team with the higher score gets a win, the other gets a loss.
        a.recordGame(scoreA, scoreB);
        b.recordGame(scoreB, scoreA);
        saveTeams();

        Team winner = scoreA > scoreB ? a : b;
        System.out.println("Saved: " + a.getName() + " " + scoreA + ", " + b.getName() + " " + scoreB
                + ". " + winner.getName() + " wins.");
    }

    // Set every team back to 0 wins, 0 losses, and 0 points. Names stay.
    private static void startOver() {
        System.out.println();
        System.out.println("This sets every team back to no wins, no losses, and no points.");
        System.out.println("Team names stay. This cannot be undone.");

        String answer = readLine("Type YES to confirm: ").trim();

        if (answer.equalsIgnoreCase("YES")) {
            for (Team t : teams) {
                t.resetResults();
            }
            saveTeams();
            System.out.println("All results were reset.");
        } else {
            System.out.println("Cancelled. Nothing was changed.");
        }
    }
    
    // main: where the program starts

    public static void main(String[] args) {
        teams = loadTeams();   // from teams.txt, or 50 fresh teams on the first run
        saveTeams();           // makes sure teams.txt exists

        mainMenu();            // runs until the user chooses Exit
    }
}
