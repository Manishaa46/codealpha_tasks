const state = {
  students: [],
  summary: null,
  search: '',
  gradeFilter: 'ALL',
  sortBy: 'avg-desc'
};

const el = (id) => document.getElementById(id);

async function api(path, options = {}) {
  const res = await fetch(path, {
    headers: { 'Content-Type': 'application/json' },
    ...options
  });
  const text = await res.text();
  const isJson = res.headers.get('content-type')?.includes('application/json');
  const data = isJson && text ? JSON.parse(text) : text;
  if (!res.ok) {
    throw new Error(data?.error || `Request failed (${res.status})`);
  }
  return data;
}

async function refreshAll() {
  try {
    const [students, summary] = await Promise.all([
      api('/api/students'),
      api('/api/summary')
    ]);
    state.students = students;
    state.summary = summary;
    renderSummary();
    renderDistribution();
    renderStudents();
  } catch (err) {
    showToast(err.message, true);
  }
}

function renderSummary() {
  const s = state.summary;
  if (!s) return;
  el('kpiAvg').textContent = `${s.classAverage.toFixed(2)}%`;
  el('kpiPassRate').textContent = `Pass Rate: ${s.passRate.toFixed(1)}%`;
  el('kpiHigh').textContent = s.highestScore.toFixed(2);
  el('kpiHighName').textContent = `Top Student: ${s.highestStudentName}`;
  el('kpiLow').textContent = s.lowestScore.toFixed(2);
  el('kpiLowName').textContent = `Needs Support: ${s.lowestStudentName}`;
  el('kpiCount').textContent = s.totalStudents;
  el('kpiTotalGrades').textContent = `${s.totalGrades} recorded scores`;
}

function renderDistribution() {
  const s = state.summary;
  if (!s) return;
  const labels = [
    { grade: 'A', range: '90–100', color: '#10b981' },
    { grade: 'B', range: '80–89', color: '#38bdf8' },
    { grade: 'C', range: '70–79', color: '#f59e0b' },
    { grade: 'D', range: '60–69', color: '#fb923c' },
    { grade: 'F', range: '< 60', color: '#f43f5e' }
  ];
  const maxCount = Math.max(1, ...s.gradeDistribution);
  el('distBars').innerHTML = labels.map((item, idx) => {
    const count = s.gradeDistribution[idx] || 0;
    const pct = Math.round((count / maxCount) * 100);
    return `
      <div class="dist-item">
        <div class="dist-top">
          <span>Grade ${item.grade} <small style="color:var(--text-muted);font-weight:500">(${item.range})</small></span>
          <span>${count}</span>
        </div>
        <div class="dist-track">
          <div class="dist-fill" style="width:${pct}%;background:${item.color}"></div>
        </div>
      </div>
    `;
  }).join('');
}

function getFilteredStudents() {
  const q = state.search.trim().toLowerCase();
  let list = state.students.filter((st) => {
    const matchesQuery = !q
      || st.name.toLowerCase().includes(q)
      || st.rollNumber.toLowerCase().includes(q);
    const matchesGrade = state.gradeFilter === 'ALL' || st.letterGrade === state.gradeFilter;
    return matchesQuery && matchesGrade;
  });

  list.sort((a, b) => {
    switch (state.sortBy) {
      case 'avg-asc': return a.average - b.average;
      case 'name-asc': return a.name.localeCompare(b.name);
      case 'id-asc': return a.id - b.id;
      case 'avg-desc':
      default: return b.average - a.average;
    }
  });
  return list;
}

function renderStudents() {
  const list = getFilteredStudents();
  el('rosterCountLabel').textContent = `Showing ${list.length} of ${state.students.length} students`;
  const tbody = el('studentTableBody');
  const empty = el('emptyState');

  if (list.length === 0) {
    tbody.innerHTML = '';
    empty.hidden = false;
    return;
  }
  empty.hidden = true;

  tbody.innerHTML = list.map((st) => {
    const initials = st.name
      .split(/\s+/)
      .slice(0, 2)
      .map((p) => p[0]?.toUpperCase() || '')
      .join('');
    const gradeClass = st.letterGrade === 'N/A' ? 'grade-NA' : `grade-${st.letterGrade}`;
    const pills = st.grades.length
      ? st.grades.map((g) => `<span class="score-pill">${escapeHtml(g.subject)}<strong>${g.score.toFixed(1)}</strong></span>`).join('')
      : `<span style="color:var(--text-muted);font-size:0.8rem">No scores yet</span>`;

    return `
      <tr>
        <td>
          <div class="student-cell">
            <div class="avatar">${escapeHtml(initials || 'S')}</div>
            <div>
              <div class="student-name">${escapeHtml(st.name)}</div>
              <div class="student-roll">${escapeHtml(st.rollNumber)} · ID #${st.id}</div>
            </div>
          </div>
        </td>
        <td><div class="score-pills">${pills}</div></td>
        <td><strong>${st.average.toFixed(2)}%</strong></td>
        <td>${st.highest.toFixed(1)}</td>
        <td>${st.lowest.toFixed(1)}</td>
        <td><span class="grade-badge ${gradeClass}">${escapeHtml(st.letterGrade)}</span></td>
        <td>
          <div class="actions-cell">
            <button class="btn btn-sm btn-ghost" onclick="openQuickScore(${st.id}, '${escapeJs(st.name)}')">+ Score</button>
            <button class="btn btn-sm btn-ghost" onclick="openEditStudent(${st.id})">Edit</button>
            <button class="btn btn-sm btn-danger-ghost" onclick="deleteStudent(${st.id}, '${escapeJs(st.name)}')">Delete</button>
          </div>
        </td>
      </tr>
    `;
  }).join('');
}

// --- Modals ---

function addSubjectRow(subject = '', score = '') {
  const row = document.createElement('div');
  row.className = 'subject-row';
  row.innerHTML = `
    <input type="text" class="subj-name" placeholder="Subject (e.g., Math)" value="${escapeHtml(subject)}" required />
    <input type="number" class="subj-score" placeholder="0–100" min="0" max="100" step="0.1" value="${score}" required />
    <button type="button" class="icon-btn" title="Remove subject" onclick="this.parentElement.remove()">✕</button>
  `;
  el('subjectRows').appendChild(row);
}

function openAddStudent() {
  el('modalTitle').textContent = 'Add New Student';
  el('editStudentId').value = '';
  el('studentName').value = '';
  el('studentRoll').value = '';
  el('subjectRows').innerHTML = '';
  addSubjectRow('Mathematics', '');
  addSubjectRow('Computer Science', '');
  el('studentModal').hidden = false;
  el('studentName').focus();
}

window.openEditStudent = function (id) {
  const st = state.students.find((s) => s.id === id);
  if (!st) return;
  el('modalTitle').textContent = `Edit ${st.name}`;
  el('editStudentId').value = st.id;
  el('studentName').value = st.name;
  el('studentRoll').value = st.rollNumber;
  el('subjectRows').innerHTML = '';
  if (st.grades.length === 0) {
    addSubjectRow('', '');
  } else {
    st.grades.forEach((g) => addSubjectRow(g.subject, g.score));
  }
  el('studentModal').hidden = false;
};

window.openQuickScore = function (id, name) {
  el('quickStudentId').value = id;
  el('quickScoreTitle').textContent = `Add Score for ${name}`;
  el('quickSubject').value = '';
  el('quickScore').value = '';
  el('quickScoreModal').hidden = false;
  el('quickSubject').focus();
};

window.deleteStudent = async function (id, name) {
  if (!confirm(`Delete student "${name}"?`)) return;
  try {
    await api(`/api/students/${id}`, { method: 'DELETE' });
    showToast(`Deleted ${name}`);
    await refreshAll();
  } catch (err) {
    showToast(err.message, true);
  }
};

async function handleStudentSubmit(e) {
  e.preventDefault();
  const id = el('editStudentId').value;
  const name = el('studentName').value.trim();
  const rollNumber = el('studentRoll').value.trim();
  const rows = [...el('subjectRows').querySelectorAll('.subject-row')];
  const grades = rows.map((r) => ({
    subject: r.querySelector('.subj-name').value.trim(),
    score: parseFloat(r.querySelector('.subj-score').value)
  })).filter((g) => g.subject && !Number.isNaN(g.score));

  try {
    if (id) {
      await api(`/api/students/${id}`, {
        method: 'PUT',
        body: JSON.stringify({ name, rollNumber, grades })
      });
      showToast(`Updated ${name}`);
    } else {
      await api('/api/students', {
        method: 'POST',
        body: JSON.stringify({ name, rollNumber, grades })
      });
      showToast(`Added ${name}`);
    }
    el('studentModal').hidden = true;
    await refreshAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

async function handleQuickScoreSubmit(e) {
  e.preventDefault();
  const id = el('quickStudentId').value;
  const subject = el('quickSubject').value.trim();
  const score = parseFloat(el('quickScore').value);
  try {
    await api(`/api/students/${id}/grades`, {
      method: 'POST',
      body: JSON.stringify({ subject, score })
    });
    el('quickScoreModal').hidden = true;
    showToast(`Added ${subject}: ${score}`);
    await refreshAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

async function openReportModal() {
  try {
    const report = await api('/api/report');
    el('reportText').textContent = report;
    el('reportModal').hidden = false;
  } catch (err) {
    showToast(err.message, true);
  }
}

function exportCsv() {
  const headers = ['ID', 'Name', 'Roll Number', 'Average', 'Highest', 'Lowest', 'Letter Grade', 'Subjects'];
  const rows = state.students.map((s) => {
    const subjStr = s.grades.map((g) => `${g.subject}:${g.score}`).join('; ');
    return [s.id, s.name, s.rollNumber, s.average.toFixed(2), s.highest.toFixed(2), s.lowest.toFixed(2), s.letterGrade, subjStr]
      .map((v) => `"${String(v).replaceAll('"', '""')}"`)
      .join(',');
  });
  const csv = [headers.join(','), ...rows].join('\n');
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = 'student_grade_report.csv';
  a.click();
  URL.revokeObjectURL(url);
  showToast('Exported student_grade_report.csv');
}

function showToast(msg, isError = false) {
  const div = document.createElement('div');
  div.className = `toast${isError ? ' error' : ''}`;
  div.textContent = msg;
  el('toastContainer').appendChild(div);
  setTimeout(() => div.remove(), 3200);
}

function escapeHtml(str) {
  return String(str)
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;');
}

function escapeJs(str) {
  return String(str).replaceAll('\\', '\\\\').replaceAll("'", "\\'");
}

// --- Event Wiring ---
el('addStudentBtn').addEventListener('click', openAddStudent);
el('closeStudentModal').addEventListener('click', () => (el('studentModal').hidden = true));
el('cancelStudentModal').addEventListener('click', () => (el('studentModal').hidden = true));
el('addSubjectRowBtn').addEventListener('click', () => addSubjectRow('', ''));
el('studentForm').addEventListener('submit', handleStudentSubmit);

el('closeQuickModal').addEventListener('click', () => (el('quickScoreModal').hidden = true));
el('cancelQuickModal').addEventListener('click', () => (el('quickScoreModal').hidden = true));
el('quickScoreForm').addEventListener('submit', handleQuickScoreSubmit);

el('reportBtn').addEventListener('click', openReportModal);
el('closeReportModal').addEventListener('click', () => (el('reportModal').hidden = true));
el('copyReportBtn').addEventListener('click', async () => {
  await navigator.clipboard.writeText(el('reportText').textContent);
  showToast('Report copied to clipboard');
});
el('printReportBtn').addEventListener('click', () => window.print());

el('exportCsvBtn').addEventListener('click', exportCsv);
el('seedBtn').addEventListener('click', async () => {
  await api('/api/seed', { method: 'POST' });
  showToast('Sample students ready');
  await refreshAll();
});

el('themeToggleBtn').addEventListener('click', () => {
  const root = document.documentElement;
  const next = root.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
  root.setAttribute('data-theme', next);
  el('themeIcon').textContent = next === 'dark' ? '☀️' : '🌙';
});

el('searchInput').addEventListener('input', (e) => {
  state.search = e.target.value;
  renderStudents();
});
el('gradeFilter').addEventListener('change', (e) => {
  state.gradeFilter = e.target.value;
  renderStudents();
});
el('sortSelect').addEventListener('change', (e) => {
  state.sortBy = e.target.value;
  renderStudents();
});

refreshAll();
