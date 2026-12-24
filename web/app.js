"use strict";

(() => {
  const normalize = (value) => value
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLocaleLowerCase("fr");

  const studentSearch = document.querySelector("#filtre-etudiants");
  const studentItems = [...document.querySelectorAll("[data-student-search]")];
  const noStudents = document.querySelector("#aucun-etudiant");

  const filterStudents = () => {
    if (!studentSearch) return;
    const query = normalize(studentSearch.value.trim());
    let visible = 0;
    studentItems.forEach((item) => {
      const matches = normalize(item.dataset.studentSearch).includes(query);
      item.hidden = !matches;
      if (matches) visible += 1;
    });
    if (noStudents) noStudents.hidden = visible !== 0;
  };

  const subjectSearch = document.querySelector("#filtre-matieres");
  const gradeFilter = document.querySelector("#filtre-notes");
  const gradeRows = [...document.querySelectorAll("[data-note-state]")];
  const noGrades = document.querySelector("#aucun-resultat");

  const filterGrades = () => {
    if (!subjectSearch && !gradeFilter) return;
    const query = normalize(subjectSearch ? subjectSearch.value.trim() : "");
    const state = gradeFilter ? gradeFilter.value : "all";
    let visible = 0;
    gradeRows.forEach((row) => {
      const matchesText = normalize(row.dataset.noteSearch).includes(query);
      const matchesState = state === "all" || row.dataset.noteState === state;
      row.hidden = !(matchesText && matchesState);
      if (matchesText && matchesState) visible += 1;
    });
    if (noGrades) noGrades.hidden = visible !== 0;
  };

  if (studentSearch) studentSearch.addEventListener("input", filterStudents);
  if (subjectSearch) subjectSearch.addEventListener("input", filterGrades);
  if (gradeFilter) gradeFilter.addEventListener("change", filterGrades);
})();
