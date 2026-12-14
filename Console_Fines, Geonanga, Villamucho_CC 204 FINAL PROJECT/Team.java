// A blueprint (class) for one team in the tournament.
// Teams can now change: the admin can rename them and record game results.
public class Team {

    // "final" means the id is set once and never changes.
    // The id is how the program tells teams apart, even if two teams get the same name.
    private final int id;
    private String name;
    private int wins;
    private int losses;
    private int pointsFor;      // points the team scored
    private int pointsAgainst;  // points the team allowed

    // A brand new team: no wins, no losses, no points.
    public Team(int id, String name) {
        this(id, name, 0, 0, 0, 0);   // calls the bigger constructor below
    }

    // Used when loading saved teams from the file.
    public Team(int id, String name, int wins, int losses,
                int pointsFor, int pointsAgainst) {
        this.id = id;
        this.name = name;
        this.wins = wins;
        this.losses = losses;
        this.pointsFor = pointsFor;
        this.pointsAgainst = pointsAgainst;
    }

    // Getters: let other classes read the private fields.
    public int getId() { return id; }
    public String getName() { return name; }
    public int getWins() { return wins; }
    public int getLosses() { return losses; }
    public int getPointsFor() { return pointsFor; }
    public int getPointsAgainst() { return pointsAgainst; }

    // Calculated value, so we don't store it. Positive means the team
    // scored more than it allowed.
    public int getPointDifference() {
        return pointsFor - pointsAgainst;
    }

    // Setter: the admin can rename the team to anything.
    public void setName(String name) {
        this.name = name;
    }

    // Records one finished game for this team.
    // "scored" is what this team scored, "allowed" is what the other team scored.
    // The higher score wins. (Rankings.java makes sure a game is never a tie.)
    public void recordGame(int scored, int allowed) {
        pointsFor += scored;
        pointsAgainst += allowed;

        if (scored > allowed) {
            wins++;     // same as wins = wins + 1
        } else {
            losses++;
        }
    }

    // Clears all results but keeps the name.
    public void resetResults() {
        wins = 0;
        losses = 0;
        pointsFor = 0;
        pointsAgainst = 0;
    }
}
