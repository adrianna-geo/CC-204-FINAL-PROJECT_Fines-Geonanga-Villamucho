// admin.js
// The admin page: record games, rename teams, and reset results.
// It sends the changes to the Java server, which does the real work and saves them.

// Where the Java server lives. Must match the port in Rankings.java.
const API_BASE = "http://localhost:8080/api";

// Grab the page elements we need to control.
const messageEl = document.getElementById("message");
const gameForm = document.getElementById("game-form");
const teamA = document.getElementById("team-a");
const teamB = document.getElementById("team-b");
const scoreA = document.getElementById("score-a");
const scoreB = document.getElementById("score-b");
const teamRows = document.getElementById("team-rows");
const resetButton = document.getElementById("reset");

// Remembers each table row so we can update it later.
// Looks like: { 5: { input: ..., record: ..., saved: "Team 05" }, ... }
const rows = {};

let firstLoad = true;

// ---------- Talking to the server ----------

// Sends form data to the server with POST. Throws an error with the server's
// message if the server says no (for example "A game cannot end in a tie").
async function postForm(path, data) {
  let response;

  try {
    // URLSearchParams turns {id: 5, name: "Lions"} into "id=5&name=Lions".
    response = await fetch(API_BASE + path, { method: "POST", body: new URLSearchParams(data) });
  } catch (err) {
    // fetch itself failed, which usually means the server is not running.
    throw new Error("Could not reach the Java server. Run Rankings.java first.");
  }

  if (!response.ok) {
    throw new Error(await response.text());
  }
}

// Asks the server for all teams, then updates the drop-downs and the table.
async function loadTeams() {
  let response;

  try {
    response = await fetch(API_BASE + "/rankings");
  } catch (err) {
    throw new Error("Could not reach the Java server. Run Rankings.java first.");
  }

  if (!response.ok) {
    throw new Error("Server responded with " + response.status);
  }

  const teams = await response.json();
  teams.sort((a, b) => a.id - b.id);   // keep the admin lists in team number order

  fillSelect(teamA, teams);
  fillSelect(teamB, teams);
  syncTable(teams);

  if (firstLoad) {
    teamB.selectedIndex = 1;   // so Team A and Team B do not start on the same team
    firstLoad = false;
  }
}

// ---------- Showing data ----------

// Fills a drop-down with every team and keeps the current choice selected.
function fillSelect(select, teams) {
  const keep = select.value;
  select.innerHTML = "";

  teams.forEach(team => {
    const option = document.createElement("option");
    option.value = team.id;
    option.textContent = team.name;
    select.appendChild(option);
  });

  if (keep) select.value = keep;
}

// Creates the table rows the first time, then only updates them afterwards.
// That way a name the admin is still typing is never wiped out.
function syncTable(teams) {
  teams.forEach(team => {
    let row = rows[team.id];

    if (!row) {
      row = createRow(team);
      rows[team.id] = row;
      teamRows.appendChild(row.tr);
    }

    row.record.textContent = team.wins + "-" + team.losses;

    // Only replace the text box if the admin has not typed a new name in it.
    if (row.input.value === row.saved) {
      row.input.value = team.name;
    }
    row.saved = team.name;
  });
}

// Builds one table row: number, name box, record, and Save button.
function createRow(team) {
  const tr = document.createElement("tr");

  const number = document.createElement("td");
  number.className = "rank";
  number.textContent = team.id;

  const nameCell = document.createElement("td");
  nameCell.className = "name-cell";
  const input = document.createElement("input");
  input.type = "text";
  input.maxLength = 30;
  input.value = team.name;
  input.setAttribute("aria-label", "Name for team number " + team.id);
  nameCell.appendChild(input);

  const record = document.createElement("td");
  record.className = "record";

  const saveCell = document.createElement("td");
  const button = document.createElement("button");
  button.type = "button";
  button.className = "secondary";
  button.textContent = "Save";
  saveCell.appendChild(button);

  tr.append(number, nameCell, record, saveCell);

  const row = { tr: tr, input: input, record: record, saved: team.name };

  // Save with the button, or by pressing Enter inside the box.
  button.addEventListener("click", () => renameTeam(team.id, row));
  input.addEventListener("keydown", event => {
    if (event.key === "Enter") renameTeam(team.id, row);
  });

  return row;
}

// Shows a message at the top. isError makes it red.
function showMessage(text, isError) {
  messageEl.textContent = text;
  messageEl.classList.toggle("error", Boolean(isError));
}

// ---------- Actions ----------

async function renameTeam(id, row) {
  try {
    await postForm("/rename", { id: id, name: row.input.value });
    showMessage("Team " + id + " is now called \"" + row.input.value.trim() + "\".");
    await loadTeams();
  } catch (err) {
    showMessage(err.message, true);
  }
}

// Runs when the "Save result" button is pressed.
gameForm.addEventListener("submit", async event => {
  event.preventDefault();   // stop the browser from reloading the page

  try {
    await postForm("/game", {
      teamA: teamA.value,
      scoreA: scoreA.value,
      teamB: teamB.value,
      scoreB: scoreB.value
    });

    const nameA = teamA.selectedOptions[0].textContent;
    const nameB = teamB.selectedOptions[0].textContent;
    showMessage("Saved: " + nameA + " " + scoreA.value + ", " + nameB + " " + scoreB.value + ".");

    scoreA.value = "";   // clear the scores, keep the teams selected
    scoreB.value = "";
    await loadTeams();   // refresh the W-L column
  } catch (err) {
    showMessage(err.message, true);
  }
});

resetButton.addEventListener("click", async () => {
  // confirm() shows an OK / Cancel box so a reset is never an accident.
  if (!confirm("Set every team back to 0 wins and 0 losses? This cannot be undone.")) {
    return;
  }

  try {
    await postForm("/reset", {});
    showMessage("All results were reset.");
    await loadTeams();
  } catch (err) {
    showMessage(err.message, true);
  }
});

// Load the teams once when the page opens.
loadTeams().catch(err => showMessage(err.message, true));
