const express = require('express');
const cors = require('cors');
const { exec } = require('child_process');
const fs = require('fs');
const path = require('path');

const app = express();
const PORT = 3000;

app.use(cors());
app.use(express.json());
app.use(express.static(path.join(__dirname, 'public')));

app.post('/api/simulate', (req, res) => {
    const { nodes, edges, k = 3, source, target } = req.body;

    if (!nodes || !edges) {
        return res.status(400).json({ error: 'Missing nodes or edges' });
    }

    // Write temp_network.txt
    let fileContent = `NODES ${nodes.length}\n`;
    nodes.forEach(node => {
        // e.g., 0 Seattle
        fileContent += `${node.id} ${node.label.replace(/\s+/g, '_')}\n`;
    });
    
    fileContent += `EDGES\n`;
    edges.forEach(edge => {
        fileContent += `${edge.from} ${edge.to} ${edge.weight}\n`;
    });

    const tempFilePath = path.join(__dirname, 'temp_network.txt');
    fs.writeFileSync(tempFilePath, fileContent);

    // Run java command
    const outputFile = 'ksp_results.txt';
    // Remove old output file if it exists to ensure we read the new one
    if (fs.existsSync(outputFile)) {
        fs.unlinkSync(outputFile);
    }

    exec(`java -cp out ksp.main.Main -k ${k} -f temp_network.txt`, (error, stdout, stderr) => {
        if (error) {
            console.error(`exec error: ${error}`);
            // Check if Java threw an error, sometimes it still writes to stdout
            if (stderr) console.error(stderr);
        }

        if (!fs.existsSync(outputFile)) {
             return res.status(500).json({ error: 'Simulation failed. Output file not generated.' });
        }

        const resultText = fs.readFileSync(outputFile, 'utf-8');
        const parsedPairs = parseKSPResults(resultText, source, target);

        res.json({
            success: true,
            results: parsedPairs,
            rawText: resultText
        });
    });
});

function parseKSPResults(text, specificSource, specificTarget) {
    const pairs = [];
    const lines = text.split('\n');
    let currentPair = null;
    let inSection = null;

    for (let i = 0; i < lines.length; i++) {
        const line = lines[i].trim();
        
        // Match: PAIR   1 : Seattle -> PaloAlto
        const pairMatch = line.match(/PAIR\s+\d+\s+:\s+(.+?)\s+->\s+(.+)/);
        if (pairMatch) {
            if (currentPair) pairs.push(currentPair);
            currentPair = {
                source: pairMatch[1],
                target: pairMatch[2],
                dijkstra: null,
                suurballe: [],
                bhandari: [],
                yen: [],
                merged: []
            };
            continue;
        }

        if (!currentPair) continue;

        if (line.includes('[Dijkstra')) {
            inSection = 'dijkstra';
            continue;
        } else if (line.includes('[Suurballe')) {
            inSection = 'suurballe';
            continue;
        } else if (line.includes('[Bhandari')) {
            inSection = 'bhandari';
            continue;
        } else if (line.includes('[Yen')) {
            inSection = 'yen';
            continue;
        } else if (line.includes('── MERGED')) {
            inSection = 'merged';
            continue;
        } else if (line.startsWith('Link-disjoint pairs in top')) {
            currentPair.disjointCount = parseInt(line.match(/\d+$/)?.[0] || '0');
            continue;
        }

        if (!line || line.startsWith('─') || line.startsWith('═') || line.startsWith('K-SHORTEST') || line.startsWith('Algorithm') || line.startsWith('Generated') || line.startsWith('Network') || line.startsWith('K value') || line.startsWith('Nodes:') || line.startsWith('Links') || line.includes('NETWORK TOPOLOGY') || line.match(/^\[\s*\d+\]/) || (line.includes('↔') && line.includes('weight='))) {
            continue;
        }

        // Parse path line
        // Example: Seattle → SaltLakeCity → PaloAlto  [cost=16.1000, hops=2] ★DISJOINT★
        // Example: #2 Seattle → SaltLakeCity → PaloAlto  [cost=16.1000, hops=2]
        let pathLine = line.replace(/^#\d+\s+/, '').trim();
        if (pathLine.length === 0) continue;

        const isDisjoint = pathLine.includes('★DISJOINT★');
        pathLine = pathLine.replace('★DISJOINT★', '').trim();

        const costMatch = pathLine.match(/\[cost=([\d.]+),\s*hops=(\d+)\]/);
        if (!costMatch) continue;

        const pathNodesStr = pathLine.substring(0, pathLine.indexOf('[')).trim();
        const nodes = pathNodesStr.split('→').map(n => n.trim());

        const pathObj = {
            nodes,
            cost: parseFloat(costMatch[1]),
            hops: parseInt(costMatch[2], 10),
            isDisjoint
        };

        if (inSection === 'dijkstra') {
            currentPair.dijkstra = pathObj;
        } else if (inSection === 'suurballe') {
            currentPair.suurballe.push(pathObj);
        } else if (inSection === 'bhandari') {
            currentPair.bhandari.push(pathObj);
        } else if (inSection === 'yen') {
            currentPair.yen.push(pathObj);
        } else if (inSection === 'merged') {
            currentPair.merged.push(pathObj);
        }
    }
    
    if (currentPair) pairs.push(currentPair);

    // If specific source/target requested, filter it
    if (specificSource && specificTarget) {
        return pairs.filter(p => p.source === specificSource && p.target === specificTarget);
    }
    return pairs;
}

app.listen(PORT, () => {
    console.log(`Server running on http://localhost:${PORT}`);
});
