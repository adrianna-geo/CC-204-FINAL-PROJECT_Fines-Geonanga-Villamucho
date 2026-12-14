// leaderboard.js
// The top 3 page: three cards with the team name, total wins, and team ID.
// Tapping a card opens the pop-up with the team's full record (details.js).
// The ranking order comes from Java, so this file never sorts anything.

// Where the Java server lives. Must match the port in Rankings.java.
const API_URL = "http://localhost:8080/api/rankings";

const TOP_COUNT = 3;         // how many teams the page shows
const REFRESH_EVERY = 5000;  // check for new results every 5 seconds (milliseconds)

// Grab the page elements we need to control.
const cardsEl = document.getElementById("cards");
const statusEl = document.getElementById("status");

// The last data we drew, so we can skip redrawing when nothing changed.
let lastJson = "";

// ---------- Loading data ----------

// quiet = true is the automatic refresh: the old cards stay on screen
// if the server cannot be reached for a moment.
async function loadLeaderboard(quiet) {
  try {
    const response = await fetch(API_URL);
    if (!response.ok) {
      throw new Error("Server responded with " + response.status);
    }

    const allTeams = await response.json();   // already ranked by Java

    // Only redraw if something changed.
    const json = JSON.stringify(allTeams);
    if (json !== lastJson) {
      lastJson = json;
      render(allTeams);
    }

    statusEl.classList.remove("error");
    statusEl.textContent = describe(allTeams);

  } catch (err) {
    if (!quiet) {
      lastJson = "";
      cardsEl.innerHTML = "";
    }
    statusEl.textContent = "Could not reach the Java server. Run Rankings.java. This page keeps trying.";
    statusEl.classList.add("error");
    console.error(err);
  }
}

// The line of text under the hint.
function describe(allTeams) {
  const gamesPlayed = allTeams.reduce((total, team) => total + team.wins + team.losses, 0);

  if (gamesPlayed === 0) {
    return "No games have been played yet. Teams are listed A to Z until results are recorded.";
  }
  return "";
}

// ---------- Showing data ----------

function render(allTeams) {
  cardsEl.innerHTML = "";   // clear the old cards

  // The first 3 teams in the list are the top 3. The rank is position + 1.
  allTeams.slice(0, TOP_COUNT).forEach((team, index) => {
    cardsEl.appendChild(buildCard(team, index + 1));
  });
}

// The medal picture: a V-shaped ribbon with a circled number under it.
// The number is only 1, 2, or 3, and we build the text ourselves, so it is safe to insert.
function medalSvg(rank) {
  return '<svg class="medal" viewBox="0 0 64 76" fill="none" stroke="currentColor" ' +
    'stroke-width="2.5" stroke-linejoin="round" aria-hidden="true">' +
    '<polygon points="4,4 24,4 32,20 40,4 60,4 40,40 24,40"></polygon>' +
    '<circle cx="32" cy="56" r="15"></circle>' +
    '<text x="32" y="56" text-anchor="middle" dominant-baseline="central" ' +
    'stroke="none">' + rank + '</text></svg>';
}

// Creates one card. It is a button, so tapping it shows the details.
function buildCard(team, rank) {
  const li = document.createElement("li");

  const button = document.createElement("button");
  button.type = "button";
  button.className = "card";
  button.setAttribute("aria-label", "Rank " + rank + ", " + team.name + ", " + team.wins +
    " wins. See more details.");

  const body = document.createElement("span");
  body.className = "card-body";

  // Small label in the top corner of the card.
  const idTag = document.createElement("span");
  idTag.className = "card-id";
  idTag.textContent = "ID #" + team.id;

  // The medal picture on the left.
  const medal = document.createElement("span");
  medal.innerHTML = medalSvg(rank);

  // The team name and total wins on the right.
  const info = document.createElement("span");
  info.className = "card-info";

  const name = document.createElement("span");
  name.className = "card-name";
  name.textContent = team.name;   // textContent so a strange team name can never inject HTML

  const wins = document.createElement("span");
  wins.className = "card-wins";
  wins.append("Total wins: ");
  const winsNumber = document.createElement("b");
  winsNumber.textContent = team.wins;
  wins.appendChild(winsNumber);

  info.append(name, wins);
  body.append(idTag, medal, info);
  button.appendChild(body);
  button.addEventListener("click", () => showTeamDetails(team, rank));   // from details.js

  li.appendChild(button);
  return li;
}

// ---------- Start ----------

loadLeaderboard();                                          // load once when the page opens
setInterval(() => loadLeaderboard(true), REFRESH_EVERY);    // then check again every 5 seconds