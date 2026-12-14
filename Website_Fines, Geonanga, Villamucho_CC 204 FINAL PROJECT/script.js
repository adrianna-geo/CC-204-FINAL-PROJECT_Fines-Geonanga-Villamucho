// script.js
// The rankings page: shows the teams 10 at a time and opens a pop-up when one is tapped.
// The teams start in ID order (Team 1 to Team 50), like the console version.
// The user can pick another sorting. The order is decided by Java (Rankings.java),
// so this file only asks for it with ?sort=... and displays the answer.

// Where the Java server lives. Must match the port in Rankings.java.
const API_URL = "http://localhost:8080/api/rankings";

const PER_PAGE = 10;         // teams shown on one page
const REFRESH_EVERY = 5000;  // check for new results every 5 seconds (milliseconds)

// Grab the page elements we need to control.
const listEl = document.getElementById("list");
const rangeEl = document.getElementById("range");
const prevButton = document.getElementById("prev");
const nextButton = document.getElementById("next");
const searchInput = document.getElementById("search");
const statusEl = document.getElementById("status");
const sortButtons = document.querySelectorAll(".sort-link");

let teams = [];       // all teams, in the order Java sent them. Starts empty until the server answers.
let page = 0;         // which page we are on (0 is the first page, teams 1 - 10)
let sortBy = "id";    // the chosen sorting: id, wins, losses, pointsFor, pointsAgainst, pointDifference, name
let lastJson = "";    // the last data we drew, so we can skip redrawing when nothing changed

// ---------- Loading data ----------

// "async" lets us use "await" to wait for the server without freezing the page.
// quiet = true is the automatic refresh: the old list stays on screen
// if the server cannot be reached for a moment.
async function loadRankings(quiet) {
  const requestedSort = sortBy;   // remember which sorting this request is for

  try {
    const response = await fetch(API_URL + "?sort=" + requestedSort);
    if (!response.ok) {
      throw new Error("Server responded with " + response.status);
    }
    const newTeams = await response.json();

    // If the user picked another sorting while we were waiting, this answer is out of date.
    if (requestedSort !== sortBy) return;

    // Only redraw if something changed.
    const json = JSON.stringify(newTeams);
    if (json !== lastJson) {
      lastJson = json;
      teams = newTeams;
      render();
    }

    statusEl.classList.remove("error");
    statusEl.textContent = describe();

  } catch (err) {
    // The most common cause: the Java program is not running.
    if (!quiet) {
      teams = [];
      lastJson = "";
      render();
    }
    statusEl.textContent = "Could not reach the Java server. Run Rankings.java. This page keeps trying.";
    statusEl.classList.add("error");
    console.error(err);
  }
}

// The line of text under the tie-break rules.
function describe() {
  const gamesPlayed = teams.reduce((total, team) => total + team.wins + team.losses, 0);

  if (gamesPlayed === 0) {
    return "No games have been played yet. Every team is 0-0, so the sorting only changes the order of names.";
  }
  return teams.length + " teams";
}

// ---------- Showing data ----------

// Rebuilds the list. Runs after loading, when the page changes, and when the search text changes.
function render() {
  const query = searchInput.value.trim().toLowerCase();
  const searching = query !== "";

  // "position" is the team's place in the FULL list in the chosen sorting (index + 1).
  // It only decides which teams are on the current page and the "1 - 10" label.
  // The number written on each bar is the team's ID, so it never changes with the sorting.
  let items = teams.map((team, index) => ({ team: team, position: index + 1 }));
  if (searching) {
    items = items.filter(item => item.team.name.toLowerCase().includes(query));
  }

  // Keep the page number inside the valid range (for example if the data changed).
  const totalPages = Math.max(1, Math.ceil(teams.length / PER_PAGE));
  page = Math.min(page, totalPages - 1);

  // While searching we show every match. Otherwise we show just the current page.
  const shown = searching ? items : items.slice(page * PER_PAGE, page * PER_PAGE + PER_PAGE);

  // The label between the arrows, like "1 - 10" or "11 - 20".
  if (searching) {
    rangeEl.textContent = shown.length + " found";
  } else if (shown.length === 0) {
    rangeEl.textContent = "0";
  } else {
    rangeEl.textContent = shown[0].position + " - " + shown[shown.length - 1].position;
  }

  prevButton.disabled = searching || page === 0;
  nextButton.disabled = searching || page >= totalPages - 1;

  listEl.innerHTML = "";   // clear the old bars

  if (shown.length === 0) {
    listEl.style.setProperty("--rows", 1);
    listEl.appendChild(buildMessage(teams.length === 0
      ? "No teams to show."
      : "No team matches \"" + searchInput.value.trim() + "\"."));
    return;
  }

  // The first half of the bars go in the left column, the second half in the right.
  const rows = Math.ceil(shown.length / 2);
  listEl.style.setProperty("--rows", rows);

  shown.forEach((item, i) => {
    listEl.appendChild(buildBar(item.team, i >= rows ? "right" : "left"));
  });
}

// Creates one purple bar: "#1 | TEAM 1", where the number is the team's ID.
// It is a button, so tapping it shows the details.
function buildBar(team, side) {
  const li = document.createElement("li");
  li.className = side;   // "left" or "right" decides which end of the bar is pointed

  const button = document.createElement("button");
  button.type = "button";
  button.className = "team-bar";

  const numberEl = document.createElement("span");
  numberEl.className = "rank";
  numberEl.textContent = "#" + team.id;   // the team's ID number

  const sepEl = document.createElement("span");
  sepEl.className = "sep";
  sepEl.textContent = "|";
  sepEl.setAttribute("aria-hidden", "true");

  const nameEl = document.createElement("span");
  nameEl.className = "name";
  nameEl.textContent = team.name;   // textContent so a strange team name can never inject HTML

  button.append(numberEl, sepEl, nameEl);

  // The pop-up (details.js) shows the team's OVERALL rank, which Java sends as team.rank.
  button.addEventListener("click", () => showTeamDetails(team, team.rank));

  li.appendChild(button);
  return li;
}

// One full-width message inside the list.
function buildMessage(text) {
  const li = document.createElement("li");
  li.className = "empty";
  li.textContent = text;
  return li;
}

// ---------- Events and start ----------

prevButton.addEventListener("click", () => { page--; render(); });
nextButton.addEventListener("click", () => { page++; render(); });
searchInput.addEventListener("input", render);   // filter as the user types

// Clicking one of the underlined sorting words.
sortButtons.forEach(button => {
  button.addEventListener("click", () => {
    sortBy = button.dataset.sort;   // reads data-sort="wins" and so on
    page = 0;                       // start again from the first page
    lastJson = "";                  // make sure the new order is drawn

    // Only the chosen word is highlighted.
    sortButtons.forEach(b => b.setAttribute("aria-pressed", b === button ? "true" : "false"));

    loadRankings();
  });
});

loadRankings();                                          // load once when the page opens
setInterval(() => loadRankings(true), REFRESH_EVERY);    // then check again every 5 seconds