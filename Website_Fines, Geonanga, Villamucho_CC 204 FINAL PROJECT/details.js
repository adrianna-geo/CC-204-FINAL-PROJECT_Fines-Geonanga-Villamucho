// details.js
// Shared by the rankings page and the top 3 page.
// showTeamDetails(team, rank) opens a pop-up with the team's full record:
// rank, wins, losses, points for, points against, and point difference.

let detailsDialog = null;   // built the first time it is needed

// Builds the pop-up once. <dialog> is a built-in HTML pop-up: it darkens the page,
// closes with the Escape key, and puts the focus back where it was.
function buildDetailsDialog() {
  const dialog = document.createElement("dialog");
  dialog.className = "details";
  dialog.setAttribute("aria-labelledby", "details-title");

  // This text is fixed and never comes from the server, so it is safe to insert.
  // The team's own data is added later with textContent.
  dialog.innerHTML =
    '<div class="details-inner">' +
    '<p class="details-id" id="details-id"></p>' +
    '<h2 id="details-title"></h2>' +
    '<dl class="stats" id="details-stats"></dl>' +
    '<button type="button" id="details-close">Close</button>' +
    '</div>';

  dialog.querySelector("#details-close").addEventListener("click", () => dialog.close());

  // Clicking the dark area outside the box also closes it.
  dialog.addEventListener("click", event => {
    if (event.target === dialog) dialog.close();
  });

  document.body.appendChild(dialog);
  return dialog;
}

// Fills the pop-up with one team's numbers and opens it.
function showTeamDetails(team, rank) {
  if (!detailsDialog) detailsDialog = buildDetailsDialog();

  document.getElementById("details-id").textContent = "ID #" + team.id;
  document.getElementById("details-title").textContent = team.name;

  const diff = team.pointDifference > 0 ? "+" + team.pointDifference : team.pointDifference;

  const stats = document.getElementById("details-stats");
  stats.innerHTML = "";
  addStat(stats, "Overall rank", "#" + rank);
  addStat(stats, "Wins", team.wins);
  addStat(stats, "Losses", team.losses);
  addStat(stats, "Points for", team.pointsFor);
  addStat(stats, "Points against", team.pointsAgainst);
  addStat(stats, "Point difference", diff);

  if (!detailsDialog.open) detailsDialog.showModal();
}

// Adds one label and value pair (a <dt> and a <dd>) to the list.
function addStat(list, label, value) {
  const wrapper = document.createElement("div");

  const dt = document.createElement("dt");
  dt.textContent = label;

  const dd = document.createElement("dd");
  dd.textContent = value;

  wrapper.append(dt, dd);
  list.appendChild(wrapper);
}
