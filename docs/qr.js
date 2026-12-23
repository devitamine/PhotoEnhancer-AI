/* Self-contained offline ISO/IEC 18004 QR Code SVG generator (Byte mode, EC Level M, Versions 1–6). */
(() => {
  'use strict';

  const VERSIONS = [
    null,
    { size: 21, blocks: 1, dataPerBlock: 16, ecPerBlock: 10, maxBytes: 14, align: [] },
    { size: 25, blocks: 1, dataPerBlock: 28, ecPerBlock: 16, maxBytes: 26, align: [6, 18] },
    { size: 29, blocks: 1, dataPerBlock: 44, ecPerBlock: 26, maxBytes: 42, align: [6, 22] },
    { size: 33, blocks: 2, dataPerBlock: 32, ecPerBlock: 18, maxBytes: 62, align: [6, 26] },
    { size: 37, blocks: 2, dataPerBlock: 43, ecPerBlock: 24, maxBytes: 84, align: [6, 30] },
    { size: 41, blocks: 4, dataPerBlock: 27, ecPerBlock: 16, maxBytes: 106, align: [6, 34] },
  ];

  // GF(256) exp/log tables with primitive polynomial 0x11d
  const GF_EXP = new Uint8Array(512);
  const GF_LOG = new Uint8Array(256);
  let val = 1;
  for (let i = 0; i < 255; i++) {
    GF_EXP[i] = val;
    GF_LOG[val] = i;
    val <<= 1;
    if (val & 0x100) val ^= 0x11d;
  }
  for (let i = 255; i < 512; i++) GF_EXP[i] = GF_EXP[i - 255];

  const gfMul = (a, b) => (a === 0 || b === 0 ? 0 : GF_EXP[GF_LOG[a] + GF_LOG[b]]);

  const polyMul = (p, q) => {
    const out = new Uint8Array(p.length + q.length - 1);
    for (let i = 0; i < p.length; i++) {
      for (let j = 0; j < q.length; j++) {
        out[i + j] ^= gfMul(p[i], q[j]);
      }
    }
    return out;
  };

  const rsGenerator = (degree) => {
    let g = new Uint8Array([1]);
    for (let i = 0; i < degree; i++) {
      g = polyMul(g, new Uint8Array([1, GF_EXP[i]]));
    }
    return g;
  };

  const rsEncode = (data, ecLen) => {
    const gen = rsGenerator(ecLen);
    const msg = new Uint8Array(data.length + ecLen);
    msg.set(data);
    for (let i = 0; i < data.length; i++) {
      const coef = msg[i];
      if (coef !== 0) {
        for (let j = 0; j < gen.length; j++) {
          msg[i + j] ^= gfMul(gen[j], coef);
        }
      }
    }
    return msg.slice(data.length);
  };

  const encodeBytes = (text) => {
    if (typeof TextEncoder !== 'undefined') {
      return new TextEncoder().encode(text);
    }
    const bytes = [];
    for (let i = 0; i < text.length; i++) bytes.push(text.charCodeAt(i) & 0xff);
    return new Uint8Array(bytes);
  };

  const buildCodewords = (bytes, spec) => {
    const totalData = spec.blocks * spec.dataPerBlock;
    const bits = [];
    const pushBits = (num, len) => {
      for (let i = len - 1; i >= 0; i--) bits.push((num >>> i) & 1);
    };

    // Byte mode indicator (0100) + 8-bit length (valid for versions 1–9)
    pushBits(0b0100, 4);
    pushBits(bytes.length, 8);
    for (const b of bytes) pushBits(b, 8);

    // Terminator (up to 4 zero bits)
    const maxBits = totalData * 8;
    const termLen = Math.min(4, maxBits - bits.length);
    for (let i = 0; i < termLen; i++) bits.push(0);
    while (bits.length % 8 !== 0) bits.push(0);

    const data = new Uint8Array(totalData);
    let idx = 0;
    for (let i = 0; i < bits.length; i += 8) {
      let byte = 0;
      for (let b = 0; b < 8; b++) byte = (byte << 1) | bits[i + b];
      data[idx++] = byte;
    }

    const pads = [0xec, 0x11];
    let padIdx = 0;
    while (idx < totalData) {
      data[idx++] = pads[padIdx & 1];
      padIdx++;
    }

    const dataBlocks = [];
    const ecBlocks = [];
    for (let b = 0; b < spec.blocks; b++) {
      const start = b * spec.dataPerBlock;
      const blk = data.slice(start, start + spec.dataPerBlock);
      dataBlocks.push(blk);
      ecBlocks.push(rsEncode(blk, spec.ecPerBlock));
    }

    const interleaved = [];
    for (let i = 0; i < spec.dataPerBlock; i++) {
      for (let b = 0; b < spec.blocks; b++) interleaved.push(dataBlocks[b][i]);
    }
    for (let i = 0; i < spec.ecPerBlock; i++) {
      for (let b = 0; b < spec.blocks; b++) interleaved.push(ecBlocks[b][i]);
    }
    return interleaved;
  };

  const formatBitsForMask = (mask) => {
    // EC Level M = 00
    const data = (0b00 << 3) | (mask & 7);
    let rem = data << 10;
    for (let i = 4; i >= 0; i--) {
      if ((rem >>> (i + 10)) & 1) rem ^= 0x537 << i;
    }
    return ((data << 10) | rem) ^ 0x5412;
  };

  const maskCondition = (mask, r, c) => {
    switch (mask) {
      case 0: return (r + c) % 2 === 0;
      case 1: return r % 2 === 0;
      case 2: return c % 3 === 0;
      case 3: return (r + c) % 3 === 0;
      case 4: return (Math.floor(r / 2) + Math.floor(c / 3)) % 2 === 0;
      case 5: return ((r * c) % 2) + ((r * c) % 3) === 0;
      case 6: return (((r * c) % 2) + ((r * c) % 3)) % 2 === 0;
      default: return (((r + c) % 2) + ((r * c) % 3)) % 2 === 0;
    }
  };

  const makeMatrix = (spec, codewords, mask) => {
    const n = spec.size;
    const mod = Array.from({ length: n }, () => new Uint8Array(n));
    const func = Array.from({ length: n }, () => new Uint8Array(n));

    const setFunc = (r, c, dark) => {
      if (r < 0 || c < 0 || r >= n || c >= n) return;
      mod[r][c] = dark ? 1 : 0;
      func[r][c] = 1;
    };

    const drawFinder = (tr, tc) => {
      for (let dr = -1; dr <= 7; dr++) {
        for (let dc = -1; dc <= 7; dc++) {
          const r = tr + dr;
          const c = tc + dc;
          if (r < 0 || c < 0 || r >= n || c >= n) continue;
          const inOuter = dr >= 0 && dr <= 6 && dc >= 0 && dc <= 6;
          const onRing = dr === 0 || dr === 6 || dc === 0 || dc === 6;
          const inCore = dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4;
          setFunc(r, c, inOuter && (onRing || inCore));
        }
      }
    };

    drawFinder(0, 0);
    drawFinder(0, n - 7);
    drawFinder(n - 7, 0);

    // Alignment patterns
    for (const r of spec.align) {
      for (const c of spec.align) {
        if ((r === 6 && c === 6) || (r === 6 && c === n - 7) || (r === n - 7 && c === 6)) {
          continue;
        }
        for (let dr = -2; dr <= 2; dr++) {
          for (let dc = -2; dc <= 2; dc++) {
            const dist = Math.max(Math.abs(dr), Math.abs(dc));
            setFunc(r + dr, c + dc, dist === 0 || dist === 2);
          }
        }
      }
    }

    // Timing patterns
    for (let i = 8; i < n - 8; i++) {
      const dark = i % 2 === 0;
      if (!func[6][i]) setFunc(6, i, dark);
      if (!func[i][6]) setFunc(i, 6, dark);
    }

    // Dark module & reserve format info areas
    setFunc(n - 8, 8, true);
    for (let i = 0; i <= 8; i++) {
      if (!func[8][i]) setFunc(8, i, false);
      if (!func[i][8]) setFunc(i, 8, false);
    }
    for (let i = n - 8; i < n; i++) {
      if (!func[8][i]) setFunc(8, i, false);
    }
    for (let i = n - 7; i < n; i++) {
      if (!func[i][8]) setFunc(i, 8, false);
    }

    // Place data + EC bits in zig-zag order
    const bitCount = codewords.length * 8;
    let bitIdx = 0;
    let up = true;
    for (let col = n - 1; col > 0; col -= 2) {
      if (col === 6) col--;
      for (let i = 0; i < n; i++) {
        const r = up ? n - 1 - i : i;
        for (let dx = 0; dx < 2; dx++) {
          const c = col - dx;
          if (func[r][c]) continue;
          let bit = 0;
          if (bitIdx < bitCount) {
            bit = (codewords[bitIdx >>> 3] >>> (7 - (bitIdx & 7))) & 1;
            bitIdx++;
          }
          if (maskCondition(mask, r, c)) bit ^= 1;
          mod[r][c] = bit;
        }
      }
      up = !up;
    }

    // Write format info bits (Copy 1 & Copy 2)
    const fmt = formatBitsForMask(mask);
    for (let i = 0; i <= 5; i++) setFunc(8, i, (fmt >>> (14 - i)) & 1);
    setFunc(8, 7, (fmt >>> 8) & 1);
    setFunc(8, 8, (fmt >>> 7) & 1);
    setFunc(7, 8, (fmt >>> 6) & 1);
    for (let i = 0; i <= 5; i++) setFunc(i, 8, (fmt >>> i) & 1);

    for (let i = 0; i <= 6; i++) setFunc(n - 1 - i, 8, (fmt >>> (14 - i)) & 1);
    for (let i = 0; i <= 7; i++) setFunc(8, n - 8 + i, (fmt >>> (7 - i)) & 1);

    return mod;
  };

  const penaltyScore = (mod) => {
    const n = mod.length;
    let score = 0;

    // Rule 1: runs of >= 5 identical modules
    for (let r = 0; r < n; r++) {
      let run = 1;
      for (let c = 1; c < n; c++) {
        if (mod[r][c] === mod[r][c - 1]) {
          run++;
        } else {
          if (run >= 5) score += 3 + (run - 5);
          run = 1;
        }
      }
      if (run >= 5) score += 3 + (run - 5);
    }
    for (let c = 0; c < n; c++) {
      let run = 1;
      for (let r = 1; r < n; r++) {
        if (mod[r][c] === mod[r - 1][c]) {
          run++;
        } else {
          if (run >= 5) score += 3 + (run - 5);
          run = 1;
        }
      }
      if (run >= 5) score += 3 + (run - 5);
    }

    // Rule 2: 2x2 solid blocks
    for (let r = 0; r < n - 1; r++) {
      for (let c = 0; c < n - 1; c++) {
        const v = mod[r][c];
        if (v === mod[r][c + 1] && v === mod[r + 1][c] && v === mod[r + 1][c + 1]) {
          score += 3;
        }
      }
    }

    // Rule 3: finder-like pattern
    const checkPattern = (arr) => {
      for (let i = 0; i <= arr.length - 11; i++) {
        if (
          arr[i] === 1 && arr[i + 1] === 0 && arr[i + 2] === 1 && arr[i + 3] === 1 &&
          arr[i + 4] === 1 && arr[i + 5] === 0 && arr[i + 6] === 1 &&
          arr[i + 7] === 0 && arr[i + 8] === 0 && arr[i + 9] === 0 && arr[i + 10] === 0
        ) score += 40;
        if (
          arr[i] === 0 && arr[i + 1] === 0 && arr[i + 2] === 0 && arr[i + 3] === 0 &&
          arr[i + 4] === 1 && arr[i + 5] === 0 && arr[i + 6] === 1 &&
          arr[i + 7] === 1 && arr[i + 8] === 1 && arr[i + 9] === 0 && arr[i + 10] === 1
        ) score += 40;
      }
    };
    for (let r = 0; r < n; r++) checkPattern(mod[r]);
    const colBuf = new Uint8Array(n);
    for (let c = 0; c < n; c++) {
      for (let r = 0; r < n; r++) colBuf[r] = mod[r][c];
      checkPattern(colBuf);
    }

    // Rule 4: dark module balance
    let dark = 0;
    for (let r = 0; r < n; r++) {
      for (let c = 0; c < n; c++) dark += mod[r][c];
    }
    const pct = (dark * 100) / (n * n);
    score += Math.floor(Math.abs(pct - 50) / 5) * 10;
    return score;
  };

  const generateMatrix = (text) => {
    const bytes = encodeBytes(String(text));
    const spec = VERSIONS.find((v) => v && bytes.length <= v.maxBytes);
    if (!spec) throw new Error(`QR payload too long (${bytes.length} bytes)`);
    const codewords = buildCodewords(bytes, spec);
    let best = null;
    let bestScore = Infinity;
    for (let mask = 0; mask < 8; mask++) {
      const m = makeMatrix(spec, codewords, mask);
      const s = penaltyScore(m);
      if (s < bestScore) {
        bestScore = s;
        best = m;
      }
    }
    return best;
  };

  const renderSvgElement = (text, label) => {
    const matrix = generateMatrix(text);
    const n = matrix.length;
    const quiet = 4;
    const dim = n + quiet * 2;

    const svgNS = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(svgNS, 'svg');
    svg.setAttribute('viewBox', `0 0 ${dim} ${dim}`);
    svg.setAttribute('role', 'img');
    svg.setAttribute('aria-label', label || 'Wallet QR code');
    svg.setAttribute('shape-rendering', 'crispEdges');

    const bg = document.createElementNS(svgNS, 'rect');
    bg.setAttribute('width', String(dim));
    bg.setAttribute('height', String(dim));
    bg.setAttribute('rx', '1.4');
    bg.setAttribute('fill', '#ffffff');
    svg.appendChild(bg);

    let d = '';
    for (let r = 0; r < n; r++) {
      for (let c = 0; c < n; c++) {
        if (matrix[r][c]) {
          d += `M${c + quiet},${r + quiet}h1v1h-1z`;
        }
      }
    }
    const path = document.createElementNS(svgNS, 'path');
    path.setAttribute('d', d);
    path.setAttribute('fill', '#111116');
    svg.appendChild(path);

    return svg;
  };

  window.PhotoEnhancerQR = { generateMatrix, renderSvgElement };
})();
