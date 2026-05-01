const NSFNET_DEFAULT = `NODES 14
# Format: ID Label X Y (X and Y are optional for positioning)
0 Seattle 67 72
1 PaloAlto 72 378
2 SanDiego 195 519
3 SaltLakeCity 327 279
4 Boulder 492 300
5 Houston 740 609
6 Lincoln 707 276
7 Champaign 920 297
8 Pittsburgh 1125 288
9 Atlanta 1015 489
10 CollegePark 1202 333
11 Ithaca 1212 228
12 Princeton 1257 291
13 AnnArbor 1032 231
EDGES
0 1 12.10
0 3 8.30
0 13 22.00
1 2 5.50
1 3 7.80
2 5 14.00
3 4 4.80
3 13 19.00
4 5 13.50
4 6 7.30
5 9 11.30
6 7 5.00
6 13 11.50
7 8 9.50
7 13 6.30
8 9 6.80
8 10 2.50
8 11 4.30
8 13 2.80
9 10 7.20
10 11 4.50
10 12 2.30
11 12 3.40
11 13 6.20
12 13 4.50`;

let network = null;
let currentNodes = new vis.DataSet([]);
let currentEdges = new vis.DataSet([]);
let rawNodes = [];
let rawEdges = [];

const defaultEdgeColor = 'rgba(255, 255, 255, 0.15)';
const highlightColors = {
    dijkstra: '#00e5ff',
    suurballe: '#00ff88',
    bhandari: '#ff2a55',
    yen: '#b829ea'
};

document.addEventListener('DOMContentLoaded', () => {
    const inputArea = document.getElementById('network-input');
    const btnLoadNsfnet = document.getElementById('btn-load-nsfnet');
    const btnUpdateGraph = document.getElementById('btn-update-graph');
    const btnSimulate = document.getElementById('btn-simulate');
    const selSource = document.getElementById('sel-source');
    const selTarget = document.getElementById('sel-target');
    const container = document.getElementById('network-view');
    const btnToggleConfig = document.getElementById('btn-toggle-config');
    const configDropdown = document.getElementById('config-dropdown');

    // Init Network
    const data = { nodes: currentNodes, edges: currentEdges };
    const options = {
        nodes: {
            shape: 'dot',
            size: 14,
            font: { color: '#f0eef5', size: 14, face: 'Outfit', vadjust: -5 },
            borderWidth: 2,
            color: {
                background: '#2b254a',
                border: '#00e5ff',
                highlight: { background: '#00e5ff', border: '#fff' }
            }
        },
        edges: {
            width: 2,
            color: { color: defaultEdgeColor, highlight: '#fff' },
            font: { color: '#8b949e', size: 11, align: 'top' },
            smooth: { type: 'continuous' }
        },
        physics: {
            enabled: true,
            barnesHut: { gravitationalConstant: -3000, centralGravity: 0.3, springLength: 150 },
            stabilization: { iterations: 200 }
        },
        interaction: { hover: true, tooltipDelay: 200, zoomView: true, dragView: true }
    };
    network = new vis.Network(container, data, options);

    // Event Listeners
    btnToggleConfig.addEventListener('click', () => {
        configDropdown.classList.toggle('hidden');
    });

    btnLoadNsfnet.addEventListener('click', () => {
        inputArea.value = NSFNET_DEFAULT;
        parseAndUpdateGraph();
    });

    btnUpdateGraph.addEventListener('click', () => {
        parseAndUpdateGraph();
        configDropdown.classList.add('hidden');
    });

    btnSimulate.addEventListener('click', runSimulation);

    // Initial load
    inputArea.value = NSFNET_DEFAULT;
    parseAndUpdateGraph();

    function parseAndUpdateGraph() {
        const text = inputArea.value;
        const lines = text.split('\n');
        
        let mode = '';
        rawNodes = [];
        rawEdges = [];
        
        for (let line of lines) {
            line = line.trim();
            if (!line || line.startsWith('#')) continue;
            
            if (line.startsWith('NODES')) { mode = 'nodes'; continue; }
            if (line.startsWith('EDGES')) { mode = 'edges'; continue; }
            
            if (mode === 'nodes') {
                const parts = line.split(/\s+/);
                if (parts.length >= 2) {
                    const nodeObj = { id: parts[0], label: parts[1] };
                    if (parts.length >= 4 && !isNaN(parts[2]) && !isNaN(parts[3])) {
                        nodeObj.x = parseFloat(parts[2]);
                        nodeObj.y = parseFloat(parts[3]);
                    }
                    rawNodes.push(nodeObj);
                }
            } else if (mode === 'edges') {
                const parts = line.split(/\s+/);
                if (parts.length >= 3) {
                    rawEdges.push({ 
                        from: parts[0], 
                        to: parts[1], 
                        weight: parts[2],
                        id: `${parts[0]}-${parts[1]}`
                    });
                }
            }
        }

        // Determine if all nodes have coordinates to structure the layout perfectly
        const hasCoords = rawNodes.length > 0 && rawNodes.every(n => n.x !== undefined && n.y !== undefined);
        network.setOptions({ physics: { enabled: !hasCoords } });

        // Update Vis Datasets
        currentNodes.clear();
        currentEdges.clear();
        
        currentNodes.add(rawNodes.map(n => {
            const visNode = { id: n.label, label: n.label, realId: n.id };
            if (hasCoords) {
                visNode.x = n.x;
                visNode.y = n.y;
                visNode.fixed = true; 
            }
            return visNode;
        }));

        currentEdges.add(rawEdges.map(e => {
            const fromNode = rawNodes.find(n => n.id === e.from)?.label;
            const toNode = rawNodes.find(n => n.id === e.to)?.label;
            return {
                id: `${fromNode}-${toNode}`,
                from: fromNode,
                to: toNode,
                label: e.weight,
                color: { color: defaultEdgeColor }
            };
        }));
        
        if (hasCoords) network.fit({ animation: true });

        // Update Selects
        selSource.innerHTML = '<option value="">-- Source --</option>';
        selTarget.innerHTML = '<option value="">-- Target --</option>';
        rawNodes.forEach(n => {
            selSource.innerHTML += `<option value="${n.label}">${n.label}</option>`;
            selTarget.innerHTML += `<option value="${n.label}">${n.label}</option>`;
        });
        
        if (rawNodes.length > 1) {
            selSource.value = rawNodes[0].label;
            selTarget.value = rawNodes[1].label;
        }

        // Reset view
        document.getElementById('results-container').innerHTML = '<div class="empty-state">Graph updated. Select nodes and run simulation.</div>';
    }

    async function runSimulation() {
        const source = selSource.value;
        const target = selTarget.value;
        const k = document.getElementById('k-input').value;

        if (!source || !target) return alert('Please select Source and Target nodes.');
        if (source === target) return alert('Source and Target cannot be the same.');

        // Add loading state
        const resultsContainer = document.getElementById('results-container');
        resultsContainer.innerHTML = '<div class="empty-state">Running simulation... ⏳</div>';
        btnSimulate.disabled = true;

        try {
            const res = await fetch('/api/simulate', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    nodes: rawNodes,
                    edges: rawEdges,
                    k,
                    source,
                    target
                })
            });

            const data = await res.json();
            
            if (data.error) throw new Error(data.error);
            
            renderResults(data.results[0], data.rawText);
        } catch (err) {
            resultsContainer.innerHTML = `<div class="empty-state" style="color: var(--danger)">Error: ${err.message}</div>`;
        } finally {
            btnSimulate.disabled = false;
        }
    }

    function renderResults(pairData, rawText) {
        const container = document.getElementById('results-container');
        container.innerHTML = '';
        
        if (!pairData) {
            container.innerHTML = '<div class="empty-state">No paths found between selected nodes.</div>';
            return;
        }

        // Helper to render path items
        const addPath = (type, algo, pathObj, labelPrefix) => {
            if (!pathObj) return;
            const pdiv = document.createElement('div');
            pdiv.className = 'path-item';
            
            let nodesHtml = pathObj.nodes.map((n, i) => {
                const arrow = i < pathObj.nodes.length - 1 ? '<span class="node-arrow">→</span>' : '';
                return `<span class="node-pill">${n}</span>${arrow}`;
            }).join(' ');

            const disjointHtml = pathObj.isDisjoint ? '<span class="disjoint-badge">★ DISJOINT</span>' : '';

            pdiv.innerHTML = `
                <div class="path-header">
                    <span class="path-algo-badge algo-${algo.toLowerCase()}">${type} ${labelPrefix}</span>
                    <span class="path-meta">Cost: ${pathObj.cost.toFixed(2)} | Hops: ${pathObj.hops} ${disjointHtml}</span>
                </div>
                <div class="path-nodes">${nodesHtml}</div>
            `;

            pdiv.addEventListener('mouseenter', () => highlightPath(pathObj.nodes, algo.toLowerCase()));
            pdiv.addEventListener('mouseleave', resetHighlight);

            container.appendChild(pdiv);
        };

        // Render sections
        if (pairData.dijkstra) {
            addPath('Dijkstra', 'dijkstra', pairData.dijkstra, '(Optimal)');
        }

        if (pairData.suurballe && pairData.suurballe.length > 0) {
            pairData.suurballe.forEach((p, i) => addPath('Suurballe', 'suurballe', p, `Path ${i+1}`));
        }

        if (pairData.bhandari && pairData.bhandari.length > 0) {
            pairData.bhandari.forEach((p, i) => addPath('Bhandari', 'bhandari', p, `Path ${i+1}`));
        }

        if (pairData.yen && pairData.yen.length > 0) {
            pairData.yen.forEach((p, i) => addPath('Yen', 'yen', p, `Top ${i+1}`));
        }

        // Expand container slightly to ensure scroll starts
        const summary = document.createElement('div');
        summary.className = 'empty-state';
        summary.innerHTML = `Disjoint pairs in top-k: ${pairData.disjointCount || 0}<br>Hover over paths to visualize.`;

        if (rawText) {
            const btnDownload = document.createElement('button');
            btnDownload.className = 'btn btn-primary';
            btnDownload.style.marginTop = '15px';
            btnDownload.style.width = '100%';
            btnDownload.innerHTML = '⬇️ Download Results File';
            btnDownload.onclick = () => {
                const blob = new Blob([rawText], { type: 'text/plain' });
                const url = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = 'ksp_results.txt';
                document.body.appendChild(a);
                a.click();
                document.body.removeChild(a);
                URL.revokeObjectURL(url);
            };
            summary.appendChild(document.createElement('br'));
            summary.appendChild(btnDownload);
        }

        container.appendChild(summary);
    }

    function highlightPath(nodesArr, algoKey) {
        const color = highlightColors[algoKey] || '#fff';
        
        // Reset edges first
        const edgesToUpdate = [];
        currentEdges.forEach(e => {
            edgesToUpdate.push({ id: e.id, color: { color: defaultEdgeColor }, width: 2, zIndex: 0 });
        });

        // Find edges corresponding to path
        for (let i = 0; i < nodesArr.length - 1; i++) {
            const n1 = nodesArr[i];
            const n2 = nodesArr[i+1];
            
            // Edges might be undirected, so check both directions
            const e1 = currentEdges.get(`${n1}-${n2}`);
            const e2 = currentEdges.get(`${n2}-${n1}`);
            
            if (e1) {
                edgesToUpdate.push({ id: e1.id, color: { color: color }, width: 5, zIndex: 1 });
            } else if (e2) {
                edgesToUpdate.push({ id: e2.id, color: { color: color }, width: 5, zIndex: 1 });
            }
        }
        
        currentEdges.update(edgesToUpdate);
    }

    function resetHighlight() {
        const edgesToUpdate = [];
        currentEdges.forEach(e => {
            edgesToUpdate.push({ id: e.id, color: { color: defaultEdgeColor }, width: 2, zIndex: 0 });
        });
        currentEdges.update(edgesToUpdate);
    }
});
