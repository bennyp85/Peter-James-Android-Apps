import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const outDir = path.resolve(__dirname, '../app/src/main/res/raw');

fs.mkdirSync(outDir, { recursive: true });

const SAMPLE_RATE = 44100;

/**
 * Writes a standard 16-bit mono PCM WAV file.
 * Android SoundPool plays 16-bit uncompressed PCM WAV directly with sub-10ms latency.
 */
function writeWav16Mono(filePath, samples) {
  const numSamples = samples.length;
  const dataBytes = numSamples * 2;
  const buffer = Buffer.alloc(44 + dataBytes);

  // RIFF header
  buffer.write('RIFF', 0);
  buffer.writeUInt32LE(36 + dataBytes, 4);
  buffer.write('WAVE', 8);

  // fmt chunk
  buffer.write('fmt ', 12);
  buffer.writeUInt32LE(16, 16); // PCM chunk size
  buffer.writeUInt16LE(1, 20);  // PCM format
  buffer.writeUInt16LE(1, 22);  // Mono
  buffer.writeUInt32LE(SAMPLE_RATE, 24);
  buffer.writeUInt32LE(SAMPLE_RATE * 2, 28); // Byte rate
  buffer.writeUInt16LE(2, 32);  // Block align
  buffer.writeUInt16LE(16, 34); // Bits per sample

  // data chunk
  buffer.write('data', 36);
  buffer.writeUInt32LE(dataBytes, 40);

  for (let i = 0; i < numSamples; i++) {
    const clamped = Math.max(-1, Math.min(1, samples[i]));
    const int16 = Math.round(clamped * 32767);
    buffer.writeInt16LE(int16, 44 + i * 2);
  }

  fs.writeFileSync(filePath, buffer);
}

function softEnvelope(t, attack, duration) {
  if (t < 0 || t > duration) return 0;
  const fadeIn = t < attack ? Math.sin((t / attack) * (Math.PI / 2)) : 1;
  const decay = Math.exp(-3.8 * (t / duration));
  const tailFade = t > duration - 0.03 ? Math.max(0, (duration - t) / 0.03) : 1;
  return fadeIn * decay * tailFade;
}

function synthesizeDrawerOpen() {
  // Warm two-note wooden marimba chime: C5 (523.25 Hz) -> G5 (783.99 Hz), 500ms
  const duration = 0.52;
  const samples = new Float32Array(Math.floor(SAMPLE_RATE * duration));
  for (let i = 0; i < samples.length; i++) {
    const t = i / SAMPLE_RATE;
    const n1 = Math.sin(2 * Math.PI * 523.25 * t) * 0.55 +
      Math.sin(2 * Math.PI * 1046.5 * t) * 0.15;
    const env1 = softEnvelope(t, 0.012, 0.32);

    const t2 = t - 0.12;
    const n2 = Math.sin(2 * Math.PI * 783.99 * Math.max(0, t2)) * 0.55 +
      Math.sin(2 * Math.PI * 1567.98 * Math.max(0, t2)) * 0.12;
    const env2 = softEnvelope(t2, 0.012, 0.38);

    samples[i] = 0.45 * (n1 * env1 + n2 * env2);
  }
  return samples;
}

function synthesizeAnchorLoop() {
  // Seamless loopable Tibetan singing-bowl hum (exact 2.0s integer period at G3 = 196.0 Hz)
  const duration = 2.0;
  const samples = new Float32Array(Math.floor(SAMPLE_RATE * duration));
  const f0 = 196.0; // 392 cycles in 2.0s
  for (let i = 0; i < samples.length; i++) {
    const t = i / SAMPLE_RATE;
    // 0.5 Hz gentle breathing shimmer completes 1 full cycle in 2.0s
    const shimmer = 0.85 + 0.15 * Math.sin(2 * Math.PI * 0.5 * t);
    const fundamental = Math.sin(2 * Math.PI * f0 * t) * 0.65;
    const fifth = Math.sin(2 * Math.PI * (f0 * 1.5) * t) * 0.18;
    const octave = Math.sin(2 * Math.PI * (f0 * 2.0) * t) * 0.12;
    samples[i] = 0.32 * shimmer * (fundamental + fifth + octave);
  }
  return samples;
}

function synthesizeDragTrickle() {
  // Delicate soft water-droplet / wind-chime trickle, 260ms
  const duration = 0.26;
  const samples = new Float32Array(Math.floor(SAMPLE_RATE * duration));
  for (let i = 0; i < samples.length; i++) {
    const t = i / SAMPLE_RATE;
    // Subtle upward droplet pitch glide from 659 Hz -> 880 Hz
    const freq = 659.25 + (880.0 - 659.25) * (1 - Math.exp(-14 * t));
    const tone = Math.sin(2 * Math.PI * freq * t) * 0.7 +
      Math.sin(2 * Math.PI * (freq * 2) * t) * 0.2;
    const env = softEnvelope(t, 0.008, duration);
    samples[i] = 0.35 * tone * env;
  }
  return samples;
}

function synthesizeLatchChord() {
  // Resonant warm harp chord: C4 (261.63), G4 (392.00), E5 (659.25), 950ms
  const duration = 0.95;
  const samples = new Float32Array(Math.floor(SAMPLE_RATE * duration));
  const notes = [
    { freq: 261.63, delay: 0.0, gain: 0.45 },
    { freq: 392.00, delay: 0.055, gain: 0.40 },
    { freq: 659.25, delay: 0.11, gain: 0.35 },
  ];
  for (let i = 0; i < samples.length; i++) {
    const t = i / SAMPLE_RATE;
    let mix = 0;
    for (const note of notes) {
      const nt = t - note.delay;
      if (nt >= 0) {
        const wave = Math.sin(2 * Math.PI * note.freq * nt) * 0.78 +
          Math.sin(2 * Math.PI * note.freq * 2 * nt) * 0.18 +
          Math.sin(2 * Math.PI * note.freq * 3 * nt) * 0.04;
        const env = softEnvelope(nt, 0.015, duration - note.delay);
        mix += note.gain * wave * env;
      }
    }
    samples[i] = 0.45 * mix;
  }
  return samples;
}

function synthesizeChimeConnect() {
  // Gentle celebratory warm bloom: G5 (783.99 Hz) + C6 (1046.50 Hz), 720ms
  const duration = 0.72;
  const samples = new Float32Array(Math.floor(SAMPLE_RATE * duration));
  for (let i = 0; i < samples.length; i++) {
    const t = i / SAMPLE_RATE;
    const n1 = Math.sin(2 * Math.PI * 783.99 * t) * softEnvelope(t, 0.01, 0.65);
    const t2 = t - 0.09;
    const n2 = Math.sin(2 * Math.PI * 1046.50 * Math.max(0, t2)) * softEnvelope(t2, 0.012, 0.60);
    samples[i] = 0.36 * (n1 + 0.85 * n2);
  }
  return samples;
}

const assets = [
  { name: 'foley_drawer_open.wav', fn: synthesizeDrawerOpen },
  { name: 'foley_anchor_loop.wav', fn: synthesizeAnchorLoop },
  { name: 'foley_drag_trickle.wav', fn: synthesizeDragTrickle },
  { name: 'foley_latch_chord.wav', fn: synthesizeLatchChord },
  { name: 'chime_connect.wav', fn: synthesizeChimeConnect },
];

for (const asset of assets) {
  const targetPath = path.join(outDir, asset.name);
  const samples = asset.fn();
  writeWav16Mono(targetPath, samples);
  console.log(`Generated ${asset.name} (${samples.length} samples)`);
}
