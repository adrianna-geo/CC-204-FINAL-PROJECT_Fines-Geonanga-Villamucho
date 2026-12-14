# Tournament Ranking System

**CC 204 Final Project**
Created by Charles Fines, Adrianna Geonanga, and Ivan Villamucho

A menu-driven Java console application that manages and ranks 50 tournament teams. Teams are ranked by wins, losses, points scored, and point difference, and ties are resolved by a fixed order of rules so the ranking is always complete and repeatable. An optional website is included as an extra.

## Tie-break rules

Two teams are compared rule by rule. The first rule that separates them decides the order.

1. Most wins
2. Fewest losses
3. Most points scored
4. Highest point difference (points for minus points against)
5. Team name (A to Z)
6. Team ID (lowest first)

Rules 5 and 6 guarantee that no two teams ever compare as equal.

## Features

- 50 pre-created teams (Team 01 to Team 50)
- View all teams in ID order
- Rename teams
- Record game results (higher score wins; ties and invalid scores are rejected)
- Rank by most wins, most losses, most points for, most points against, or most point difference
- Top 3 leaderboard
- Start over (resets all results, keeps names)
- Automatic saving to `teams.txt`

## Sorting algorithm

Ranking uses Java's built-in `List.sort()`, which is TimSort, a hybrid of merge sort and insertion sort, with a custom comparator (`compareTeams`) that applies the tie-break rules.

| Case | Time complexity |
|---|---|
| Best | O(n) |
| Average | O(n log n) |
| Worst | O(n log n) |

## Run the console app

    javac Team.java RankingsConsole.java
    java RankingsConsole

## Optional: web interface

The project also includes a simple website with a rankings page (browse, search, and sort), a top 3 leaderboard page, and an admin page (record games, rename teams, reset results). It runs on a Java backend (`Rankings.java`) that uses the same ranking logic.

    javac Team.java Rankings.java
    java Rankings

Then open `index.html` in a browser. The server runs at `http://localhost:8080`.

## Files

| File | Purpose |
|---|---|
| `Team.java` | Team data and game recording |
| `RankingsConsole.java` | Console application and ranking logic |
| `Rankings.java` | Backend server for the website |
| `index.html`, `leaderboard.html`, `admin.html` | Website pages |
| `style.css`, `effects.css` | Website styles |
| `script.js`, `leaderboard.js`, `admin.js`, `details.js` | Website scripts |
| `teams.txt` | Saved team data |
