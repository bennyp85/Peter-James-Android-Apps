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
 * Android SoundPool decodes 16-bit PCM WAV directly with <10ms latency,
 * and Android R.raw.* resource IDs are extension-agnostic.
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
  buffer.writeUInt32LE(16, 16);
  buffer.writeUInt16LE(1, 20); // PCM
  buffer.writeUInt16LE(1, 22); // Mono
  buffer.writeUInt32LE(SAMPLE_RATE, 24);
  buffer.writeUInt32LE(SAMPLE_RATE * 2, 28);
  buffer.writeUInt16LE(2, 32);
  buffer.writeUInt16LE(16, 34);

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

/** Deterministic PRNG for reproducible textured noise across builds. */
function createRng(seed) {
  let s = seed >>> 0;
  return () => {
    s = (s * 1664525 + 1013904223) >>> 0;
    return (s / 4294967296) * 2 - 1;
  };
}

/** Crossfades tail into head so looping samples click-free at loop boundary. */
function makeSeamlessLoop(samples, overlapSamples = 2205) {
  const n = samples.length;
  const out = new Float32Array(n);
  out.set(samples);
  for (let i = 0; i < overlapSamples; i++) {
    const alpha = i / overlapSamples;
    const fadeIn = Math.sin(alpha * (Math.PI / 2));
    const fadeOut = Math.cos(alpha * (Math.PI / 2));
    const tailIdx = n - overlapSamples + i;
    out[i] = samples[i] * fadeIn + samples[tailIdx] * fadeOut;
    out[tailIdx] = out[i];
  }
  return out;
}

function softEnvelope(t, attack, duration, decayRate = 4.2) {
  if (t < 0 || t > duration) return 0;
  const fadeIn = t < attack ? Math.sin((t / attack) * (Math.PI / 2)) : 1;
  const decay = Math.exp(-decayRate * (t / duration));
  const tailFade = t > duration - 0.025 ? Math.max(0, (duration - t) / 0.025) : 1;
  return fadeIn * decay * tailFade;
}

/**
 * 1) foley_sliding_slate_loop.wav (2.0s seamless loop)
 * Low-pass filtered slate-on-wood friction noise + warm sanded oak body resonance.
 */
function synthesizeSlidingSlateLoop() {
  const duration = 2.0;
  const length = Math.floor(SAMPLE_RATE * duration);
  const raw = new Float32Array(length);
  const rng = createRng(104729);

  let lp1 = 0;
  let lp2 = 0;
  let grainEnv = 0.5;
  for (let i = 0; i < length; i++) {
    const t = i / SAMPLE_RATE;
    const white = rng();
    // Two-pole low-pass for smooth slate-on-oak grain (~550 Hz warmth)
    lp1 += 0.085 * (white - lp1);
    lp2 += 0.055 * (lp1 - lp2);
    // Subtle micro-grain texture modulation
    if (i % 128 === 0) {
      grainEnv = 0.72 + 0.28 * (0.5 + 0.5 * rng());
    }
    const woodResonance =
      Math.sin(2 * Math.PI * 118.0 * t) * 0.14 +
      Math.sin(2 * Math.PI * 176.0 * t) * 0.08;
    raw[i] = Math.max(-0.9, Math.min(0.9, (lp2 * 2.1 * grainEnv + woodResonance) * 0.55));
  }
  return makeSeamlessLoop(raw, 4410);
}

/**
 * 2) foley_sand_timer_rise.wav (2.0s seamless loop)
 * Gentle airy sand texture + warm singing-bowl drone (G3 = 196 Hz + fifth + octave)
 * whose pitch scales smoothly via SoundPool.setRate(0.8f..1.2f) during 2s hold.
 */
function synthesizeSandTimerRise() {
  const duration = 2.0;
  const length = Math.floor(SAMPLE_RATE * duration);
  const raw = new Float32Array(length);
  const rng = createRng(224737);

  let bpLow = 0;
  let bpHigh = 0;
  const f0 = 196.0; // Exact integer cycles over 2.0s (392 cycles)
  for (let i = 0; i < length; i++) {
    const t = i / SAMPLE_RATE;
    const white = rng();
    bpLow += 0.22 * (white - bpLow);
    bpHigh += 0.04 * (bpLow - bpHigh);
    const sandAir = (bpLow - bpHigh) * 0.35;

    const shimmer = 0.88 + 0.12 * Math.sin(2 * Math.PI * 1.0 * t);
    const harmonic =
      Math.sin(2 * Math.PI * f0 * t) * 0.55 +
      Math.sin(2 * Math.PI * (f0 * 1.5) * t) * 0.22 +
      Math.sin(2 * Math.PI * (f0 * 2.0) * t) * 0.10;

    raw[i] = 0.40 * shimmer * (harmonic + sandAir);
  }
  return makeSeamlessLoop(raw, 4410);
}

/**
 * 3) foley_stone_lock_chime.wav (0.85s)
 * Deep resonant stone-set chime (D4 + A4 + F#5 gentle warm bloom) on 2.0s hold completion.
 */
function synthesizeStoneLockChime() {
  const duration = 0.85;
  const samples = new Float32Array(Math.floor(SAMPLE_RATE * duration));
  const notes = [
    { freq: 293.66, delay: 0.0, gain: 0.52 },
    { freq: 440.00, delay: 0.045, gain: 0.38 },
    { freq: 587.33, delay: 0.095, gain: 0.26 },
  ];
  for (let i = 0; i < samples.length; i++) {
    const t = i / SAMPLE_RATE;
    let mix = 0;
    for (const note of notes) {
      const nt = t - note.delay;
      if (nt >= 0) {
        const wave =
          Math.sin(2 * Math.PI * note.freq * nt) * 0.80 +
          Math.sin(2 * Math.PI * (note.freq * 2.0) * nt) * 0.15 +
          Math.sin(2 * Math.PI * (note.freq * 3.0) * nt) * 0.05;
        const env = softEnvelope(nt, 0.012, duration - note.delay, 4.6);
        mix += note.gain * wave * env;
      }
    }
    samples[i] = 0.48 * mix;
  }
  return samples;
}

/**
 * 4) foley_snap_tok.wav (0.18s)
 * Crisp organic woody/stone "tok" on edge snap without harsh click.
 */
function synthesizeSnapTok() {
  const duration = 0.18;
  const samples = new Float32Array(Math.floor(SAMPLE_RATE * duration));
  for (let i = 0; i < samples.length; i++) {
    const t = i / SAMPLE_RATE;
    // Slight downward pitch bend gives authentic stone-on-wood settling thud
    const bodyFreq = 310.0 + 180.0 * Math.exp(-95.0 * t);
    const body = Math.sin(2 * Math.PI * bodyFreq * t) * 0.72;
    const woodyKnock = Math.sin(2 * Math.PI * 820.0 * t) * 0.28 * Math.exp(-60.0 * t);
    const env = softEnvelope(t, 0.003, duration, 8.5);
    samples[i] = 0.65 * (body + woodyKnock) * env;
  }
  return samples;
}

/**
 * 5) turn_patient_marimba.wav (0.65s)
 * Warm resonant low marimba note (G3 = 196.0 Hz + wooden 4th partial).
 */
function synthesizePatientMarimba() {
  const duration = 0.65;
  const samples = new Float32Array(Math.floor(SAMPLE_RATE * duration));
  const f0 = 196.0;
  for (let i = 0; i < samples.length; i++) {
    const t = i / SAMPLE_RATE;
    const fundamental = Math.sin(2 * Math.PI * f0 * t) * 0.78;
    const fourthHarmonic = Math.sin(2 * Math.PI * (f0 * 3.98) * t) * 0.22 * Math.exp(-24.0 * t);
    const mallet = Math.sin(2 * Math.PI * 520.0 * t) * 0.12 * Math.exp(-85.0 * t);
    const env = softEnvelope(t, 0.006, duration, 5.2);
    samples[i] = 0.58 * (fundamental + fourthHarmonic + mallet) * env;
  }
  return samples;
}

/**
 * 6) turn_volunteer_woodblock.wav (0.18s)
 * Crisp high woodblock tap (B5 = 987.77 Hz + hollow cavity resonance).
 */
function synthesizeVolunteerWoodblock() {
  const duration = 0.18;
  const samples = new Float32Array(Math.floor(SAMPLE_RATE * duration));
  for (let i = 0; i < samples.length; i++) {
    const t = i / SAMPLE_RATE;
    const tone1 = Math.sin(2 * Math.PI * 987.77 * t) * 0.65;
    const tone2 = Math.sin(2 * Math.PI * 1567.98 * t) * 0.28 * Math.exp(-32.0 * t);
    const hollow = Math.sin(2 * Math.PI * 493.88 * t) * 0.18;
    const env = softEnvelope(t, 0.002, duration, 9.0);
    samples[i] = 0.55 * (tone1 + tone2 + hollow) * env;
  }
  return samples;
}

const assets = [
  { name: 'foley_sliding_slate_loop.wav', fn: synthesizeSlidingSlateLoop },
  { name: 'foley_sand_timer_rise.wav', fn: synthesizeSandTimerRise },
  { name: 'foley_stone_lock_chime.wav', fn: synthesizeStoneLockChime },
  { name: 'foley_snap_tok.wav', fn: synthesizeSnapTok },
  { name: 'turn_patient_marimba.wav', fn: synthesizePatientMarimba },
  { name: 'turn_volunteer_woodblock.wav', fn: synthesizeVolunteerWoodblock },
];

for (const asset of assets) {
  const targetPath = path.join(outDir, asset.name);
  const samples = asset.fn();
  writeWav16Mono(targetPath, samples);
  console.log(`Generated ${asset.name} (${samples.length} samples)`);
}
