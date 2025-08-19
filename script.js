document.addEventListener("DOMContentLoaded", function() {
  const csvFileInput = document.getElementById('csvFileInput');
  const processBtn = document.getElementById('processBtn');
  const exportBtn = document.getElementById('exportBtn');
  const toggleScaleBtn = document.getElementById('toggleScaleBtn');
  const infoBtn = document.getElementById('infoBtn');
  const summaryOutput = document.getElementById('summaryOutput');
  const ctx = document.getElementById('barChart').getContext('2d');

  const calcModal = document.getElementById('calcModal');
  const closeModal = document.getElementById('closeModal');

  let csvData;       // CSV file content as text
  let avgScores = {}; // Processed average scores per Parent_Education_Level
  let chart;         // Chart.js instance

  // Global scale mode: "zoom" (default) shows decimals; "full" shows whole numbers.
  let scaleMode = "zoom";

  // Global color palettes.
  const backgroundColorsPalette = [
    'rgba(139, 69, 19, 0.6)',
    'rgba(160, 82, 45, 0.6)',
    'rgba(210, 105, 30, 0.6)',
    'rgba(205, 133, 63, 0.6)',
    'rgba(222, 184, 135, 0.6)'
  ];
  const borderColorsPalette = [
    'rgba(139, 69, 19, 1)',
    'rgba(160, 82, 45, 1)',
    'rgba(210, 105, 30, 1)',
    'rgba(205, 133, 63, 1)',
    'rgba(222, 184, 135, 1)'
  ];

  // CSV file selection
  csvFileInput.addEventListener('change', function(event) {
    const file = event.target.files[0];
    if (file) {
      const reader = new FileReader();
      reader.onload = function(e) {
        csvData = e.target.result;
        alert('CSV file loaded successfully!');
      };
      reader.onerror = function() {
        alert('Error reading CSV file. Please try again.');
      };
      reader.readAsText(file);
    }
  });

  // Process Data button
  processBtn.addEventListener('click', () => {
    if (!csvData) {
      alert('Please select a CSV file first.');
      return;
    }
    try {
      processCSVData(csvData);
      updateSummary();
      drawChart();
    } catch (error) {
      alert('An error occurred while processing the data: ' + error.message);
    }
  });

  // Export Data button (CSV, JPG, PNG)
  exportBtn.addEventListener('click', () => {
    if (Object.keys(avgScores).length === 0) {
      alert('No processed data to export. Please process the file first.');
      return;
    }
    let type = prompt("Enter export type (csv, jpg, png):", "csv");
    if (!type) return;
    type = type.toLowerCase().trim();
    if (type === "csv") {
      exportCSV();
      alert('CSV data exported successfully!');
    } else if (type === "jpg" || type === "png") {
      const canvas = document.getElementById('barChart');
      let dataURL = canvas.toDataURL(type === "jpg" ? 'image/jpeg' : 'image/png');
      const link = document.createElement("a");
      link.href = dataURL;
      link.download = "ChartExport." + type;
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      alert('Chart image exported successfully!');
    } else {
      alert('Invalid export type. Please enter "csv", "jpg", or "png".');
    }
  });

  // Toggle Scale button: switch between zoom (decimal ticks) and full scale (whole number ticks)
  toggleScaleBtn.addEventListener('click', () => {
    if (scaleMode === "zoom") {
      scaleMode = "full";
      toggleScaleBtn.textContent = "Full Scale Mode";
    } else {
      scaleMode = "zoom";
      toggleScaleBtn.textContent = "Zoom Mode";
    }
    if (chart) {
      // Delay tick callback update until after animation completes
      animateScaleTransition(() => {
        chart.options.scales.y.ticks.callback = scaleMode === "full"
          ? value => value
          : value => Number(value).toFixed(2);
        chart.update('none');
      });
    }
  });

  // Info Modal events
  infoBtn.addEventListener('click', () => {
    calcModal.style.display = "block";
  });
  closeModal.addEventListener('click', () => { calcModal.style.display = "none"; });
  window.addEventListener('click', (event) => {
    if (event.target == calcModal) { calcModal.style.display = "none"; }
  });

  // Process CSV and compute averages
  function processCSVData(data) {
    avgScores = {};
    const rows = data.split('\n').map(row => row.split(','));
    if (rows.length < 2) {
      throw new Error('CSV file does not contain enough data.');
    }
    const headers = rows[0].map(header => header.trim());
    const parentEduIndex = headers.indexOf("Parent_Education_Level");
    const totalScoreIndex = headers.indexOf("Total_Score");
    if (parentEduIndex === -1 || totalScoreIndex === -1) {
      throw new Error('Required columns not found in CSV file.');
    }
    const scoresMap = {};
    for (let i = 1; i < rows.length; i++) {
      const row = rows[i];
      if (row.length <= Math.max(parentEduIndex, totalScoreIndex)) continue;
      const parentEdu = row[parentEduIndex].trim();
      const totalScoreStr = row[totalScoreIndex].trim();
      if (!parentEdu || !totalScoreStr) continue;
      const score = parseFloat(totalScoreStr);
      if (isNaN(score)) continue;
      if (!scoresMap[parentEdu]) {
        scoresMap[parentEdu] = [];
      }
      scoresMap[parentEdu].push(score);
    }
    for (const [level, scores] of Object.entries(scoresMap)) {
      const sum = scores.reduce((acc, cur) => acc + cur, 0);
      avgScores[level] = sum / scores.length;
    }
  }

  // Update summary section
  function updateSummary() {
    let summaryHTML = "<p class='subheading'>Average Total Score by Parent Education Level</p>";
    summaryHTML += "<ul style='list-style: none; padding: 0; margin: 0; font-family: sans-serif;'>";
    Object.keys(avgScores).forEach((level, i) => {
      const color = backgroundColorsPalette[i % backgroundColorsPalette.length];
      summaryHTML += `<li style="margin-bottom: 8px; display: flex; align-items: center;">
        <span style="display:inline-block; width:20px; height:20px; background-color:${color}; margin-right:10px; border: 1px solid #8B4513;"></span>
        <span>${level}: ${avgScores[level].toFixed(2)}</span>
      </li>`;
    });
    summaryHTML += "</ul>";
    summaryOutput.innerHTML = summaryHTML;
  }

  // Draw chart using Chart.js – setting both min and max based on scaleMode
  function drawChart() {
    const labels = Object.keys(avgScores);
    const data = Object.values(avgScores);
    const maxScore = Math.max(...data);
    let yMin, yMax, tickCallback;
    if (scaleMode === "full") {
      yMin = 0;
      yMax = Math.ceil((maxScore * 1.1) / 10) * 10;
      tickCallback = value => value;
    } else {
      const minScore = Math.min(...data);
      const margin = 0.2;
      yMin = minScore - margin;
      yMax = maxScore + margin;
      tickCallback = value => Number(value).toFixed(2);
    }
    const backgroundColors = labels.map((_, i) => backgroundColorsPalette[i % backgroundColorsPalette.length]);
    const borderColors = labels.map((_, i) => borderColorsPalette[i % borderColorsPalette.length]);

    if (chart) { chart.destroy(); }
    chart = new Chart(ctx, {
      type: 'bar',
      data: {
        labels: labels,
        datasets: [{
          label: 'Average Total Score in Bar Graph',
          data: data,
          backgroundColor: backgroundColors,
          borderColor: borderColors,
          borderWidth: 1,
          borderRadius: 5,
          barPercentage: 0.6,
          categoryPercentage: 0.7
        }]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        animation: { duration: 1000 },
        layout: {
          // No extra left padding here so the overall canvas remains centered
          padding: {
            left: 0,
            right: 10,
            top: 10,
            bottom: 10
          }
        },
        scales: {
          y: {
            beginAtZero: false,
            min: yMin,
            max: yMax,
            ticks: { 
              callback: tickCallback,
              color: '#D2B48C',
              font: { family: 'Press Start 2P', size: 10 }
            },
            grid: { color: 'rgba(210, 180, 140, 0.2)' }
          },
          x: {
            ticks: { 
              color: '#D2B48C',
              font: { family: 'Press Start 2P', size: 10 }
            },
            grid: { display: false },
            // Enable offset to center the bars in their categories
            offset: true
          }
        },
        plugins: {
          legend: {
            labels: { 
              boxWidth: 0, 
              color: '#D2B48C', 
              font: { family: 'Press Start 2P', size: 10 } 
            }
          },
        
        }
        
      }
    });
  }

  // Easing function for smoother transition
  function easeInOutQuad(t) {
    return t < 0.5 ? 2*t*t : -1 + (4 - 2*t)*t;
  }

  // Animate Y-axis scale transition (smooth zoom effect) – interpolates both min and max using easing.
  // Accepts an optional callback (onComplete) that runs after animation finishes.
  function animateScaleTransition(onComplete) {
    if (!chart) return;
    const dataValues = Object.values(avgScores);
    const maxScore = Math.max(...dataValues);
    let targetMin, targetMax;
    if (scaleMode === "full") {
      targetMin = 0;
      targetMax = Math.ceil((maxScore * 1.1) / 10) * 10;
    } else {
      const minScore = Math.min(...dataValues);
      const margin = 0.2;
      targetMin = minScore - margin;
      targetMax = maxScore + margin;
    }
    
    const duration = 1000; // duration in ms
    const startTime = performance.now();
    const initialMin = chart.options.scales.y.min;
    const initialMax = chart.options.scales.y.max;
    
    function animate(now) {
      const elapsed = now - startTime;
      let progress = elapsed / duration;
      if (progress > 1) progress = 1;
      const easedProgress = easeInOutQuad(progress);
      
      let currentMin = initialMin + (targetMin - initialMin) * easedProgress;
      let currentMax = initialMax + (targetMax - initialMax) * easedProgress;
      
      if (scaleMode === "full") {
        chart.options.scales.y.min = Math.round(currentMin);
        chart.options.scales.y.max = Math.round(currentMax);
      } else {
        chart.options.scales.y.min = Number(currentMin.toFixed(2));
        chart.options.scales.y.max = Number(currentMax.toFixed(2));
      }
      
      chart.update('none');
      
      if (progress < 1) {
        requestAnimationFrame(animate);
      } else {
        // Ensure final values are set exactly
        if (scaleMode === "full") {
          chart.options.scales.y.min = targetMin;
          chart.options.scales.y.max = targetMax;
        } else {
          chart.options.scales.y.min = Number(targetMin.toFixed(2));
          chart.options.scales.y.max = Number(targetMax.toFixed(2));
        }
        chart.update('none');
        if (onComplete) onComplete();
      }
    }
    
    requestAnimationFrame(animate);
  }

  // Export CSV data
  function exportCSV() {
    let csvContent = "Parent_Education_Level,Average_Total_Score\n";
    for (const [level, avg] of Object.entries(avgScores)) {
      csvContent += `${level},${avg}\n`;
    }
    const blob = new Blob([csvContent], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = "ProcessedData.csv";
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
  }
});
