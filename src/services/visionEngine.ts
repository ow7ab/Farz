import type {
  ImageCategory,
  ImageMatchCandidate,
  ImageMatchStatus,
  RecognitionSample,
  VisualEmbedding,
} from '../types/models';

const FEATURE_SIZE = 64;
const THUMB_MAX_DIM = 360;
const STORED_MAX_DIM = 1280;

function l2Normalize(vec: number[]): number[] {
  let sumSq = 0;
  for (let i = 0; i < vec.length; i++) {
    sumSq += vec[i] * vec[i];
  }
  const norm = Math.sqrt(sumSq);
  if (norm < 1e-8) return vec.map(() => 0);
  return vec.map((v) => v / norm);
}

export function cosineSimilarity(a: number[], b: number[]): number {
  const len = Math.min(a.length, b.length);
  if (len === 0) return 0;
  let dot = 0;
  let normA = 0;
  let normB = 0;
  for (let i = 0; i < len; i++) {
    dot += a[i] * b[i];
    normA += a[i] * a[i];
    normB += b[i] * b[i];
  }
  const denom = Math.sqrt(normA) * Math.sqrt(normB);
  if (denom < 1e-8) return 0;
  return Math.max(0, Math.min(1, dot / denom));
}

function rgbToHsv(r: number, g: number, b: number): [number, number, number] {
  const rn = r / 255;
  const gn = g / 255;
  const bn = b / 255;
  const max = Math.max(rn, gn, bn);
  const min = Math.min(rn, gn, bn);
  const d = max - min;
  let h = 0;
  if (d > 1e-5) {
    if (max === rn) h = ((gn - bn) / d) % 6;
    else if (max === gn) h = (bn - rn) / d + 2;
    else h = (rn - gn) / d + 4;
    h *= 60;
    if (h < 0) h += 360;
  }
  const s = max === 0 ? 0 : d / max;
  return [h, s, max];
}

function extractColorVector(imgData: ImageData): number[] {
  const { data, width, height } = imgData;
  // 2x2 spatial grid x (8 hue bins + 4 RGB/luma stats + 4 sat/val bins) -> compact color distribution
  // Global 24-bin RGB/HSV + 4 quadrants x 18 dims = 96 dims total
  const globalHist = new Array<number>(24).fill(0);
  const qHist = [
    new Array<number>(18).fill(0),
    new Array<number>(18).fill(0),
    new Array<number>(18).fill(0),
    new Array<number>(18).fill(0),
  ];

  const halfW = width / 2;
  const halfH = height / 2;

  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const idx = (y * width + x) * 4;
      const r = data[idx];
      const g = data[idx + 1];
      const b = data[idx + 2];
      const [h, s, v] = rgbToHsv(r, g, b);

      // Global bins: 8 hue, 4 sat, 4 val, 8 coarse rgb
      const hBin = Math.min(7, Math.floor(h / 45));
      const sBin = Math.min(3, Math.floor(s * 4));
      const vBin = Math.min(3, Math.floor(v * 4));
      const rgbBin =
        ((r >= 128 ? 1 : 0) << 2) | ((g >= 128 ? 1 : 0) << 1) | (b >= 128 ? 1 : 0);

      if (s > 0.12) {
        globalHist[hBin] += 1;
      }
      globalHist[8 + sBin] += 1;
      globalHist[12 + vBin] += 1;
      globalHist[16 + rgbBin] += 1;

      const qi = (y >= halfH ? 2 : 0) + (x >= halfW ? 1 : 0);
      const q = qHist[qi];
      if (s > 0.12) {
        q[Math.min(5, Math.floor(h / 60))] += 1;
      }
      q[6 + Math.min(3, Math.floor(v * 4))] += 1;
      q[10 + rgbBin] += 1;
    }
  }

  return l2Normalize([...globalHist, ...qHist[0], ...qHist[1], ...qHist[2], ...qHist[3]]);
}

function extractGrayscale(imgData: ImageData): Float32Array {
  const { data, width, height } = imgData;
  const gray = new Float32Array(width * height);
  for (let i = 0; i < width * height; i++) {
    const idx = i * 4;
    gray[i] = (0.299 * data[idx] + 0.587 * data[idx + 1] + 0.114 * data[idx + 2]) / 255;
  }
  return gray;
}

function extractEdgeVector(gray: Float32Array, width: number, height: number): {
  edgeVector: number[];
  edgeDensity: number;
  meanBrightness: number;
} {
  // 3x3 spatial grid x 8 orientation bins = 72 dims (unsigned gradient 0..180 deg)
  const cells = new Array<number>(9 * 8).fill(0);
  let strongEdges = 0;
  let totalPixels = 0;
  let sumLum = 0;

  for (let y = 1; y < height - 1; y++) {
    const gyCell = Math.min(2, Math.floor((y / height) * 3));
    for (let x = 1; x < width - 1; x++) {
      const gxCell = Math.min(2, Math.floor((x / width) * 3));
      const idx = y * width + x;
      sumLum += gray[idx];

      // Sobel gradient
      const gx =
        -gray[idx - width - 1] +
        gray[idx - width + 1] -
        2 * gray[idx - 1] +
        2 * gray[idx + 1] -
        gray[idx + width - 1] +
        gray[idx + width + 1];
      const gy =
        -gray[idx - width - 1] -
        2 * gray[idx - width] -
        gray[idx - width + 1] +
        gray[idx + width - 1] +
        2 * gray[idx + width] +
        gray[idx + width + 1];

      const mag = Math.sqrt(gx * gx + gy * gy);
      totalPixels++;
      if (mag > 0.18) strongEdges++;

      if (mag > 0.03) {
        let angle = (Math.atan2(gy, gx) * 180) / Math.PI;
        if (angle < 0) angle += 180;
        const bin = Math.min(7, Math.floor(angle / 22.5));
        cells[(gyCell * 3 + gxCell) * 8 + bin] += mag;
      }
    }
  }

  return {
    edgeVector: l2Normalize(cells),
    edgeDensity: totalPixels > 0 ? strongEdges / totalPixels : 0,
    meanBrightness: totalPixels > 0 ? sumLum / totalPixels : 0.5,
  };
}

function extractDHashAndLayout(sourceCanvas: HTMLCanvasElement): {
  dHash: string;
  layoutVector: number[];
} {
  // 9x8 for 64-bit dHash
  const hashCanvas = document.createElement('canvas');
  hashCanvas.width = 9;
  hashCanvas.height = 8;
  const hctx = hashCanvas.getContext('2d', { willReadFrequently: true });
  if (!hctx) {
    return { dHash: '0000000000000000', layoutVector: new Array(64).fill(0) };
  }
  hctx.drawImage(sourceCanvas, 0, 0, 9, 8);
  const hData = hctx.getImageData(0, 0, 9, 8).data;

  const gray9x8: number[] = [];
  for (let i = 0; i < 9 * 8; i++) {
    const idx = i * 4;
    gray9x8.push(0.299 * hData[idx] + 0.587 * hData[idx + 1] + 0.114 * hData[idx + 2]);
  }

  let bits = '';
  for (let y = 0; y < 8; y++) {
    for (let x = 0; x < 8; x++) {
      const left = gray9x8[y * 9 + x];
      const right = gray9x8[y * 9 + x + 1];
      bits += left > right ? '1' : '0';
    }
  }

  let hex = '';
  for (let i = 0; i < 64; i += 4) {
    hex += parseInt(bits.slice(i, i + 4), 2).toString(16);
  }

  // Zero-mean normalized 8x8 luminance vector for brightness-invariant layout matching
  const layoutRaw: number[] = [];
  let mean = 0;
  for (let y = 0; y < 8; y++) {
    for (let x = 0; x < 8; x++) {
      const val = gray9x8[y * 9 + x] / 255;
      layoutRaw.push(val);
      mean += val;
    }
  }
  mean /= 64;
  const centered = layoutRaw.map((v) => v - mean);

  return {
    dHash: hex,
    layoutVector: l2Normalize(centered),
  };
}

export function dHashSimilarity(hexA: string, hexB: string): number {
  if (!hexA || !hexB || hexA.length !== hexB.length) return 0;
  let dist = 0;
  for (let i = 0; i < hexA.length; i++) {
    const a = parseInt(hexA[i], 16);
    const b = parseInt(hexB[i], 16);
    let x = a ^ b;
    while (x) {
      dist += x & 1;
      x >>= 1;
    }
  }
  const maxBits = hexA.length * 4;
  return Math.max(0, 1 - dist / maxBits);
}

function drawRegionToImageData(
  img: HTMLImageElement,
  sx: number,
  sy: number,
  sw: number,
  sh: number,
  targetSize: number,
): { canvas: HTMLCanvasElement; imageData: ImageData } {
  const canvas = document.createElement('canvas');
  canvas.width = targetSize;
  canvas.height = targetSize;
  const ctx = canvas.getContext('2d', { willReadFrequently: true });
  if (!ctx) {
    throw new Error('Canvas 2D context is unavailable');
  }
  ctx.imageSmoothingEnabled = true;
  ctx.imageSmoothingQuality = 'high';
  ctx.drawImage(img, sx, sy, sw, sh, 0, 0, targetSize, targetSize);
  return { canvas, imageData: ctx.getImageData(0, 0, targetSize, targetSize) };
}

function resizeToDataUrl(
  img: HTMLImageElement,
  maxDim: number,
  quality: number,
): string {
  const w = img.naturalWidth || img.width;
  const h = img.naturalHeight || img.height;
  const scale = Math.min(1, maxDim / Math.max(w, h, 1));
  const outW = Math.max(1, Math.round(w * scale));
  const outH = Math.max(1, Math.round(h * scale));
  const canvas = document.createElement('canvas');
  canvas.width = outW;
  canvas.height = outH;
  const ctx = canvas.getContext('2d');
  if (!ctx) return '';
  ctx.drawImage(img, 0, 0, outW, outH);
  return canvas.toDataURL('image/jpeg', quality);
}

async function computeSha256Hex(buffer: ArrayBuffer): Promise<string> {
  if (crypto?.subtle?.digest) {
    const hashBuffer = await crypto.subtle.digest('SHA-256', buffer);
    return Array.from(new Uint8Array(hashBuffer))
      .map((b) => b.toString(16).padStart(2, '0'))
      .join('');
  }
  // Deterministic fallback hash if WebCrypto subtle is restricted
  const bytes = new Uint8Array(buffer);
  let h1 = 0xdeadbeef ^ bytes.length;
  let h2 = 0x41c6ce57 ^ bytes.length;
  for (let i = 0; i < bytes.length; i++) {
    const ch = bytes[i];
    h1 = Math.imul(h1 ^ ch, 2654435761);
    h2 = Math.imul(h2 ^ ch, 1597334677);
  }
  h1 = Math.imul(h1 ^ (h1 >>> 16), 2246822507) ^ Math.imul(h2 ^ (h2 >>> 13), 3266489909);
  h2 = Math.imul(h2 ^ (h2 >>> 16), 2246822507) ^ Math.imul(h1 ^ (h1 >>> 13), 3266489909);
  return (h2 >>> 0).toString(16).padStart(8, '0') + (h1 >>> 0).toString(16).padStart(8, '0');
}

interface TextDetectorResult {
  rawValue?: string;
}

interface TextDetectorConstructor {
  new (): { detect: (source: ImageBitmapSource) => Promise<TextDetectorResult[]> };
}

/**
 * Attempts strictly on-device OCR using the browser's native Shape Detection TextDetector API
 * when supported (no external requests or image uploads). Falls back cleanly to empty string.
 */
async function attemptLocalTextDetection(source: HTMLCanvasElement): Promise<string> {
  const win = window as unknown as { TextDetector?: TextDetectorConstructor };
  if (!win.TextDetector) return '';
  try {
    const detector = new win.TextDetector();
    const results = await detector.detect(source);
    return results
      .map((r) => (r.rawValue || '').trim())
      .filter(Boolean)
      .join(' ')
      .slice(0, 1200);
  } catch {
    return '';
  }
}

export function isLocalTextDetectorAvailable(): boolean {
  return typeof window !== 'undefined' && 'TextDetector' in window;
}

function loadImageElement(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => resolve(img);
    img.onerror = () => reject(new Error('Failed to decode image'));
    img.src = src;
  });
}

export interface AnalyzedImageResult {
  width: number;
  height: number;
  sizeBytes: number;
  mimeType: string;
  format: string;
  contentHash: string;
  dataUrl: string;
  thumbnailUrl: string;
  embedding: VisualEmbedding;
  ocrText: string;
}

export async function analyzeImageFile(file: File | Blob, fileName = 'image.jpg'): Promise<AnalyzedImageResult> {
  const buffer = await file.arrayBuffer();
  const contentHash = await computeSha256Hex(buffer);
  const mimeType = file.type || 'image/jpeg';
  const format = extractFormat(fileName, mimeType);

  const objectUrl = URL.createObjectURL(file);
  try {
    const img = await loadImageElement(objectUrl);
    return await analyzeImageElement(img, {
      sizeBytes: file.size,
      mimeType,
      format,
      contentHash,
    });
  } finally {
    URL.revokeObjectURL(objectUrl);
  }
}

export async function analyzeImageFromUrl(url: string, fileName: string): Promise<AnalyzedImageResult> {
  const res = await fetch(url);
  const blob = await res.blob();
  return analyzeImageFile(blob, fileName);
}

async function analyzeImageElement(
  img: HTMLImageElement,
  meta: { sizeBytes: number; mimeType: string; format: string; contentHash: string },
): Promise<AnalyzedImageResult> {
  const width = img.naturalWidth || img.width;
  const height = img.naturalHeight || img.height;

  // 1. Full-frame analysis
  const full = drawRegionToImageData(img, 0, 0, width, height, FEATURE_SIZE);
  const colorVector = extractColorVector(full.imageData);
  const gray = extractGrayscale(full.imageData);
  const { edgeVector, edgeDensity, meanBrightness } = extractEdgeVector(gray, FEATURE_SIZE, FEATURE_SIZE);
  const { dHash, layoutVector } = extractDHashAndLayout(full.canvas);

  // 2. Center 75% crop analysis for crop-resilient matching
  const cw = width * 0.75;
  const ch = height * 0.75;
  const cx = (width - cw) / 2;
  const cy = (height - ch) / 2;
  const crop = drawRegionToImageData(img, cx, cy, cw, ch, FEATURE_SIZE);
  const centerCropColor = extractColorVector(crop.imageData);
  const cropGray = extractGrayscale(crop.imageData);
  const { edgeVector: centerCropEdge } = extractEdgeVector(cropGray, FEATURE_SIZE, FEATURE_SIZE);

  // 3. Optional strictly local OCR via browser Shape Detection API
  const ocrText = await attemptLocalTextDetection(full.canvas);

  // 4. Compact stored image and cached thumbnail (avoids loading full-res into memory repeatedly)
  const dataUrl = resizeToDataUrl(img, STORED_MAX_DIM, 0.84);
  const thumbnailUrl = resizeToDataUrl(img, THUMB_MAX_DIM, 0.72);

  const aspectRatio = Math.max(0.2, Math.min(5, width / Math.max(1, height)));

  return {
    width,
    height,
    sizeBytes: meta.sizeBytes,
    mimeType: meta.mimeType,
    format: meta.format,
    contentHash: meta.contentHash,
    dataUrl,
    thumbnailUrl,
    embedding: {
      colorVector,
      edgeVector,
      layoutVector,
      dHash,
      aspectRatio,
      edgeDensity,
      meanBrightness,
      centerCropColor,
      centerCropEdge,
    },
    ocrText,
  };
}

function extractFormat(fileName: string, mimeType: string): string {
  const ext = fileName.split('.').pop()?.toLowerCase();
  if (ext && ['jpg', 'jpeg', 'png', 'webp', 'gif', 'bmp', 'heic', 'avif'].includes(ext)) {
    return ext === 'jpeg' ? 'JPG' : ext.toUpperCase();
  }
  const fromMime = mimeType.split('/')[1]?.toUpperCase();
  if (fromMime === 'JPEG') return 'JPG';
  return fromMime || 'IMG';
}

function tokenizeText(text: string): Set<string> {
  if (!text) return new Set();
  const tokens = text
    .toLowerCase()
    .replace(/[^\p{L}\p{N}\s]+/gu, ' ')
    .split(/\s+/)
    .filter((t) => t.length >= 2);
  return new Set(tokens);
}

function textOverlapSimilarity(a: string, b: string): number {
  const setA = tokenizeText(a);
  const setB = tokenizeText(b);
  if (setA.size === 0 || setB.size === 0) return 0;
  let intersection = 0;
  for (const token of setA) {
    if (setB.has(token)) intersection++;
  }
  const union = setA.size + setB.size - intersection;
  return union > 0 ? intersection / union : 0;
}

export function compareEmbeddings(
  target: VisualEmbedding,
  targetText: string,
  ref: VisualEmbedding,
  refText: string,
): {
  score: number;
  colorScore: number;
  edgeScore: number;
  layoutScore: number;
  hashScore: number;
  textScore: number;
} {
  // Full-to-full color plus crop-resilient best color match
  const fullColor = cosineSimilarity(target.colorVector, ref.colorVector);
  const cropColorA = target.centerCropColor
    ? cosineSimilarity(target.centerCropColor, ref.colorVector)
    : 0;
  const cropColorB = ref.centerCropColor
    ? cosineSimilarity(target.colorVector, ref.centerCropColor)
    : 0;
  const colorScore = Math.max(fullColor, cropColorA * 0.96, cropColorB * 0.96);

  // Full-to-full HOG edge layout plus crop-resilient match
  const fullEdge = cosineSimilarity(target.edgeVector, ref.edgeVector);
  const cropEdgeA = target.centerCropEdge
    ? cosineSimilarity(target.centerCropEdge, ref.edgeVector)
    : 0;
  const cropEdgeB = ref.centerCropEdge
    ? cosineSimilarity(target.edgeVector, ref.centerCropEdge)
    : 0;
  const edgeScore = Math.max(fullEdge, cropEdgeA * 0.96, cropEdgeB * 0.96);

  const layoutScore = cosineSimilarity(target.layoutVector, ref.layoutVector);
  const hashScore = dHashSimilarity(target.dHash, ref.dHash);
  const textScore = textOverlapSimilarity(targetText, refText);

  // Aspect & edge density mild structural agreement
  const ratioDiff = Math.abs(Math.log(target.aspectRatio / Math.max(0.1, ref.aspectRatio)));
  const aspectAgreement = Math.exp(-ratioDiff * 0.8);

  const hasText = targetText.trim().length > 0 && refText.trim().length > 0;
  const visualScore =
    edgeScore * 0.36 +
    colorScore * 0.28 +
    layoutScore * 0.20 +
    hashScore * 0.10 +
    aspectAgreement * 0.06;

  // Blend OCR similarity smoothly when both images carry text
  const score = hasText
    ? Math.min(1, visualScore * 0.78 + textScore * 0.22)
    : Math.min(1, visualScore);

  return {
    score,
    colorScore,
    edgeScore,
    layoutScore,
    hashScore,
    textScore,
  };
}

export function classifyImageEmbedding(
  embedding: VisualEmbedding,
  ocrText: string,
  categories: ImageCategory[],
  samples: RecognitionSample[],
  defaultThreshold: number,
  reviewFloor: number,
): {
  categoryId: string | null;
  confidence: number;
  matchStatus: ImageMatchStatus;
  candidates: ImageMatchCandidate[];
} {
  const enabledCategories = categories.filter((c) => c.enabled);
  const candidates: ImageMatchCandidate[] = [];

  for (const cat of enabledCategories) {
    const catSamples = samples.filter((s) => s.categoryId === cat.id);
    if (catSamples.length === 0) continue;

    // Best individual sample match
    let bestMatch = {
      score: 0,
      colorScore: 0,
      edgeScore: 0,
      layoutScore: 0,
      hashScore: 0,
      textScore: 0,
      sampleId: catSamples[0].id,
    };

    for (const s of catSamples) {
      const m = compareEmbeddings(embedding, ocrText, s.embedding, s.ocrText);
      if (m.score > bestMatch.score) {
        bestMatch = { ...m, sampleId: s.id };
      }
    }

    // Multi-sample centroid bonus when multiple samples exist
    let finalScore = bestMatch.score;
    if (catSamples.length >= 2) {
      const colorDim = catSamples[0].embedding.colorVector.length;
      const edgeDim = catSamples[0].embedding.edgeVector.length;
      const avgColor = new Array<number>(colorDim).fill(0);
      const avgEdge = new Array<number>(edgeDim).fill(0);
      for (const s of catSamples) {
        for (let i = 0; i < colorDim; i++) avgColor[i] += s.embedding.colorVector[i];
        for (let i = 0; i < edgeDim; i++) avgEdge[i] += s.embedding.edgeVector[i];
      }
      const centroidScore =
        cosineSimilarity(embedding.edgeVector, l2Normalize(avgEdge)) * 0.56 +
        cosineSimilarity(embedding.colorVector, l2Normalize(avgColor)) * 0.44;
      finalScore = bestMatch.score * 0.72 + centroidScore * 0.28;
    }

    candidates.push({
      categoryId: cat.id,
      score: Number(finalScore.toFixed(4)),
      colorScore: Number(bestMatch.colorScore.toFixed(4)),
      edgeScore: Number(bestMatch.edgeScore.toFixed(4)),
      layoutScore: Number(bestMatch.layoutScore.toFixed(4)),
      hashScore: Number(bestMatch.hashScore.toFixed(4)),
      textScore: Number(bestMatch.textScore.toFixed(4)),
      matchedSampleId: bestMatch.sampleId,
    });
  }

  candidates.sort((a, b) => b.score - a.score);

  if (candidates.length === 0) {
    return {
      categoryId: null,
      confidence: 0,
      matchStatus: 'unclassified',
      candidates: [],
    };
  }

  const top = candidates[0];
  const category = enabledCategories.find((c) => c.id === top.categoryId);
  const threshold = category?.confidenceThreshold ?? defaultThreshold;

  if (top.score >= threshold) {
    return {
      categoryId: top.categoryId,
      confidence: top.score,
      matchStatus: 'classified',
      candidates: candidates.slice(0, 5),
    };
  }

  if (top.score >= reviewFloor) {
    return {
      categoryId: top.categoryId,
      confidence: top.score,
      matchStatus: 'needs_review',
      candidates: candidates.slice(0, 5),
    };
  }

  return {
    categoryId: null,
    confidence: top.score,
    matchStatus: 'unclassified',
    candidates: candidates.slice(0, 5),
  };
}
