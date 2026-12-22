#!/usr/bin/env node
/**
 * Kopje Caverns (antcolonies:kopje_caverns) — Deterministic Procedural Cave Network Generator
 * Single Source of Truth for both the Interactive 3D Seed-Explorer Studio AND Claude's Step 7 Java Port!
 *
 * Generates complete, shallow, interconnected multi-chamber African granite cave systems (y_rel = 0..22,
 * placed in world at surfaceY - 17 so chambers sit shallow at y ≈ 46..66 beneath Rocky Steppe!).
 *
 * 3 Distinct Network Archetypes (seed-rotated, mirrored, and organically roughened):
 *   1. SUN_CASCADE_SYSTEM     — Open Sun-Shaft Sinkhole Dome (w/ walkable spiral terrace) -> Curved Tuff Arch
 *                               -> 4-Tier Travertine Rimstone Cascade -> Kitum Salt-Lick Gallery + Side Sun-Crack
 *   2. TWIN_SINKHOLE_CROSSING — Main Sinkhole Dome -> Wide Rimstone Amphitheater -> Second Skylight Oasis
 *                               + branching dim Kitum Salt-Lick Vault (walk in one skylight, out another!)
 *   3. GROTTO_DEEP_SANCTUARY  — Sloped Walkable Grotto Entry Tunnel -> Rimstone Cascade Hall
 *                               -> Grand Sun-Shaft Cathedral -> Hidden Kitum Salt Sanctuary w/ Cave Art
 *
 * Usage (from C:\Ant Mod\neon-studio):
 *   node tools/kopje_caverns_shape.js check         # Verify 30 seeds (walkability, skylights, zero floating decor)
 *   node tools/kopje_caverns_shape.js export-golden # Export canonical JSON + 12 golden seeds for Java parity test
 */
'use strict';

const fs = require('fs');
const path = require('path');

// =============================================================================
// Deterministic PRNG & 2D/3D Value Noise (Easy 1:1 Java Port!)
// =============================================================================
function hash3(x, y, z, seed) {
  let h = Math.imul(x | 0, 374761393)
        ^ Math.imul(y | 0, 668265263)
        ^ Math.imul(z | 0, 2147483647)
        ^ Math.imul(seed | 0, 1442695041);
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
}
function hash2(x, z, seed) { return hash3(x, 0, z, seed); }
function vnoise2(x, z, seed) {
  const ix = Math.floor(x), iz = Math.floor(z);
  const fx = x - ix, fz = z - iz;
  const ux = fx * fx * (3 - 2 * fx), uz = fz * fz * (3 - 2 * fz);
  const a = hash2(ix, iz, seed), b = hash2(ix + 1, iz, seed);
  const c = hash2(ix, iz + 1, seed), d = hash2(ix + 1, iz + 1, seed);
  return (a + (b - a) * ux) * (1 - uz) + (c + (d - c) * ux) * uz;
}
function fbm2(x, z, seed) {
  return vnoise2(x, z, seed) * 0.65 + vnoise2(x * 2.13, z * 2.13, seed + 79) * 0.35;
}
function clamp(v, lo, hi) { return v < lo ? lo : (v > hi ? hi : v); }

// =============================================================================
// Block Palette Codes (Exact 1:1 Mapping to Real Minecraft + AntColonies IDs!)
// =============================================================================
const B = {
  AIR: 0,
  // Pure-Vanilla 1.21.1 Shell
  TUFF: 1,
  DRIPSTONE: 2,
  ANDESITE: 3,
  CALCITE: 4,
  PACKED_MUD: 5,
  COBBLESTONE: 6,
  ROOTED_DIRT: 7,
  WATER: 8,
  TUFF_SLAB: 9,
  TUFF_SLAB_TOP: 10,
  ANDESITE_SLAB: 11,
  // Surface Rocky Steppe Rim
  STEPPE_GRIT: 12,
  BEDROCK_PAVEMENT: 13,
  KOPJE_BERRY_SHRUB: 14,
  // Pass 4 Kopje Caverns Signature Blocks
  TRAVERTINE: 15,
  TRAVERTINE_SLAB: 16,
  WET_TRAVERTINE: 17,
  SALT_PILLAR_BASE: 18,
  SALT_PILLAR_MID: 19,
  SALT_PILLAR_TOP: 20,
  SALT_PILLAR_STUMP: 21,
  SALT_CRUST_THIN: 22,
  SALT_CRUST_THICK: 23,
  SALT_CRUST_CLUSTER: 24,
  SEEP_CURTAIN_BODY: 25,
  SEEP_CURTAIN_TIP: 26,
  SEEP_CRESS: 27,
  // Reused Pass 3 Grotto Kit
  CAVE_ROOT_TOP: 28,
  CAVE_ROOT_MID: 29,
  CAVE_ROOT_TIP: 30,
  GROTTO_FERN: 31,
  GROTTO_MOSS: 32,
  SALT_VEIN: 33,
  ROCK_ART_ELAND: 34,
  ROCK_ART_ELEPHANT: 35,
  ROCK_ART_GIRAFFE: 36,
  LICHEN_GOLD: 37,
  // Surface Perched Fig Accent (on sinkhole granite rim)
  FIG_BARK: 38,
  FIG_LEAF_SHADE: 39,
  FIG_LEAF_SUN: 40,
};

const BLOCK_ID_MAP = {
  [B.AIR]: 'minecraft:air',
  [B.TUFF]: 'minecraft:tuff',
  [B.DRIPSTONE]: 'minecraft:dripstone_block',
  [B.ANDESITE]: 'minecraft:andesite',
  [B.CALCITE]: 'minecraft:calcite',
  [B.PACKED_MUD]: 'minecraft:packed_mud',
  [B.COBBLESTONE]: 'minecraft:cobblestone',
  [B.ROOTED_DIRT]: 'minecraft:rooted_dirt',
  [B.WATER]: 'minecraft:water',
  [B.TUFF_SLAB]: 'minecraft:tuff_slab[type=bottom]',
  [B.TUFF_SLAB_TOP]: 'minecraft:tuff_slab[type=top]',
  [B.ANDESITE_SLAB]: 'minecraft:andesite_slab[type=bottom]',
  [B.STEPPE_GRIT]: 'antcolonies:steppe_grit',
  [B.BEDROCK_PAVEMENT]: 'antcolonies:bedrock_pavement',
  [B.KOPJE_BERRY_SHRUB]: 'antcolonies:kopje_berry_shrub[stage=fruiting]',
  [B.TRAVERTINE]: 'antcolonies:travertine_rimstone',
  [B.TRAVERTINE_SLAB]: 'antcolonies:travertine_rimstone_slab[type=bottom]',
  [B.WET_TRAVERTINE]: 'antcolonies:wet_travertine',
  [B.SALT_PILLAR_BASE]: 'antcolonies:kopje_salt_pillar[part=base]',
  [B.SALT_PILLAR_MID]: 'antcolonies:kopje_salt_pillar[part=mid]',
  [B.SALT_PILLAR_TOP]: 'antcolonies:kopje_salt_pillar[part=top]',
  [B.SALT_PILLAR_STUMP]: 'antcolonies:kopje_salt_pillar[part=stump]',
  [B.SALT_CRUST_THIN]: 'antcolonies:kopje_salt_crust[stage=thin]',
  [B.SALT_CRUST_THICK]: 'antcolonies:kopje_salt_crust[stage=thick]',
  [B.SALT_CRUST_CLUSTER]: 'antcolonies:kopje_salt_crust[stage=cluster]',
  [B.SEEP_CURTAIN_BODY]: 'antcolonies:cave_seep_curtain[part=body]',
  [B.SEEP_CURTAIN_TIP]: 'antcolonies:cave_seep_curtain[part=tip]',
  [B.SEEP_CRESS]: 'antcolonies:seep_cress',
  [B.CAVE_ROOT_TOP]: 'antcolonies:rock_fig_cave_root[part=top]',
  [B.CAVE_ROOT_MID]: 'antcolonies:rock_fig_cave_root[part=mid]',
  [B.CAVE_ROOT_TIP]: 'antcolonies:rock_fig_cave_root[part=tip]',
  [B.GROTTO_FERN]: 'antcolonies:grotto_fern',
  [B.GROTTO_MOSS]: 'antcolonies:grotto_moss',
  [B.SALT_VEIN]: 'antcolonies:kopje_salt_vein',
  [B.ROCK_ART_ELAND]: 'antcolonies:kopje_rock_art[motif=eland]',
  [B.ROCK_ART_ELEPHANT]: 'antcolonies:kopje_rock_art[motif=elephant]',
  [B.ROCK_ART_GIRAFFE]: 'antcolonies:kopje_rock_art[motif=giraffe]',
  [B.LICHEN_GOLD]: 'antcolonies:granite_lichen[tone=gold]',
  [B.FIG_BARK]: 'antcolonies:rock_fig_log',
  [B.FIG_LEAF_SHADE]: 'antcolonies:rock_fig_leaves[tint=normal]',
  [B.FIG_LEAF_SUN]: 'antcolonies:rock_fig_leaves[tint=flush]',
};

function isSolidBlock(b) {
  return b !== B.AIR && b !== B.WATER && b !== B.CAVE_ROOT_TOP && b !== B.CAVE_ROOT_MID && b !== B.CAVE_ROOT_TIP
      && b !== B.SEEP_CURTAIN_BODY && b !== B.SEEP_CURTAIN_TIP && b !== B.GROTTO_FERN && b !== B.GROTTO_MOSS
      && b !== B.SEEP_CRESS && b !== B.ROCK_ART_ELAND && b !== B.ROCK_ART_ELEPHANT && b !== B.ROCK_ART_GIRAFFE
      && b !== B.LICHEN_GOLD && b !== B.KOPJE_BERRY_SHRUB && b !== B.SALT_CRUST_THIN && b !== B.SALT_CRUST_THICK
      && b !== B.SALT_CRUST_CLUSTER;
}
function isPassable(b) {
  return !isSolidBlock(b) && b !== B.SALT_PILLAR_BASE && b !== B.SALT_PILLAR_MID && b !== B.SALT_PILLAR_TOP && b !== B.SALT_PILLAR_STUMP;
}
function isStandable(b) {
  return isSolidBlock(b) || b === B.WATER || b === B.SALT_CRUST_THIN || b === B.SALT_CRUST_THICK;
}

const ARCHETYPES = ['SUN_CASCADE_SYSTEM', 'TWIN_SINKHOLE_CROSSING', 'GROTTO_DEEP_SANCTUARY'];

// =============================================================================
// Core Procedural Cavern Network Generator
// Grid coordinates: x in [0..SX-1], y in [0..SY-1], z in [0..SZ-1]
// Surface level: SURFACE_Y = 17 (cavern vaults sit cleanly at y = 2..15 -> 2 to 15 blocks below surface!)
// =============================================================================
function generateCavern(archetype, seed) {
  const SX = 46, SY = 24, SZ = 32;
  const SURF_Y = 17;
  const grid = new Uint8Array(SX * SY * SZ);
  // Track which blocks were explicitly touched by the cavern (so worldgen only replaces cavern shell, never giant cube!)
  const carvedShell = new Uint8Array(SX * SY * SZ);

  const inB = (x, y, z) => x >= 0 && x < SX && y >= 0 && y < SY && z >= 0 && z < SZ;
  const idx = (x, y, z) => (y * SZ + z) * SX + x;
  const get = (x, y, z) => inB(x, y, z) ? grid[idx(x, y, z)] : B.AIR;
  const set = (x, y, z, v, markShell = true) => {
    x = Math.floor(x); y = Math.floor(y); z = Math.floor(z);
    if (!inB(x, y, z)) return;
    const i = idx(x, y, z);
    grid[i] = v;
    if (markShell) carvedShell[i] = 1;
  };

  // Seed-driven subtle jitter so every seed is fresh & organic
  const jx = (k, amp) => Math.round((hash2(k, 11, seed) - 0.5) * 2 * amp);
  const jz = (k, amp) => Math.round((hash2(k, 37, seed) - 0.5) * 2 * amp);
  const mirrorZ = hash2(99, 13, seed) > 0.5;
  const mapZ = (z) => mirrorZ ? (SZ - 1 - z) : z;

  // ---------------------------------------------------------------------------
  // 1. Plan Room Graph per Archetype
  // ---------------------------------------------------------------------------
  const rooms = [];
  const tunnels = [];
  const skylights = []; // { cx, cz, r, floorY, roomIdx }
  const rimstoneSpecs = []; // { cx, cz, dirX, dirZ, topY, tiers }
  const saltRooms = [];
  let entryRamp = null; // { x0, z0, x1, z1, yTop, yBot } for GROTTO_DEEP_SANCTUARY

  if (archetype === 'SUN_CASCADE_SYSTEM') {
    const r0 = { kind: 'sinkhole', cx: 11 + jx(1, 1), cz: mapZ(15 + jz(1, 2)), rx: 7.2, rz: 6.8, floorY: 7, ceilY: 16 };
    const r1 = { kind: 'rimstone', cx: 23 + jx(2, 1), cz: mapZ(16 + jz(2, 2)), rx: 7.5, rz: 6.4, floorY: 4, ceilY: 14 };
    const r2 = { kind: 'salt',     cx: 35 + jx(3, 1), cz: mapZ(14 + jz(3, 2)), rx: 6.8, rz: 6.5, floorY: 3, ceilY: 13 };
    const r3 = { kind: 'alcove',   cx: 24 + jx(4, 1), cz: mapZ(7 + jz(4, 1)),  rx: 4.5, rz: 4.2, floorY: 6, ceilY: 14 };
    rooms.push(r0, r1, r2, r3);
    tunnels.push(
      { a: r0, b: r1, w: 3.4, h: 5.5 },
      { a: r1, b: r2, w: 3.0, h: 5.0 },
      { a: r1, b: r3, w: 2.6, h: 4.5 }
    );
    skylights.push({ cx: r0.cx, cz: r0.cz, r: 3.3, floorY: r0.floorY, isMain: true });
    skylights.push({ cx: r3.cx, cz: r3.cz, r: 1.5, floorY: r3.floorY, isMain: false });
    rimstoneSpecs.push({ cx: r1.cx, cz: r1.cz, startX: r0.cx + 3, endX: r2.cx - 4, topY: r0.floorY, botY: r2.floorY });
    saltRooms.push(r2);
  }
  else if (archetype === 'TWIN_SINKHOLE_CROSSING') {
    const r0 = { kind: 'sinkhole', cx: 10 + jx(1, 1), cz: mapZ(15 + jz(1, 2)), rx: 7.0, rz: 6.8, floorY: 7, ceilY: 16 };
    const r1 = { kind: 'rimstone', cx: 22 + jx(2, 1), cz: mapZ(16 + jz(2, 2)), rx: 7.2, rz: 6.5, floorY: 4, ceilY: 14 };
    const r2 = { kind: 'sinkhole', cx: 35 + jx(3, 1), cz: mapZ(19 + jz(3, 1)), rx: 6.0, rz: 5.8, floorY: 5, ceilY: 16 };
    const r3 = { kind: 'salt',     cx: 29 + jx(4, 1), cz: mapZ(8 + jz(4, 1)),  rx: 6.5, rz: 5.5, floorY: 3, ceilY: 13 };
    rooms.push(r0, r1, r2, r3);
    tunnels.push(
      { a: r0, b: r1, w: 3.5, h: 5.5 },
      { a: r1, b: r2, w: 3.2, h: 5.2 },
      { a: r1, b: r3, w: 2.9, h: 5.0 }
    );
    skylights.push({ cx: r0.cx, cz: r0.cz, r: 3.3, floorY: r0.floorY, isMain: true });
    skylights.push({ cx: r2.cx, cz: r2.cz, r: 2.7, floorY: r2.floorY, isMain: true });
    rimstoneSpecs.push({ cx: r1.cx, cz: r1.cz, startX: r0.cx + 3, endX: r1.cx + 5, topY: r0.floorY, botY: r1.floorY });
    saltRooms.push(r3);
  }
  else { // GROTTO_DEEP_SANCTUARY
    const r0 = { kind: 'rimstone', cx: 16 + jx(1, 1), cz: mapZ(15 + jz(1, 2)), rx: 7.0, rz: 6.2, floorY: 6, ceilY: 14 };
    const r1 = { kind: 'sinkhole', cx: 27 + jx(2, 1), cz: mapZ(16 + jz(2, 2)), rx: 7.4, rz: 7.0, floorY: 5, ceilY: 16 };
    const r2 = { kind: 'salt',     cx: 37 + jx(3, 1), cz: mapZ(12 + jz(3, 2)), rx: 6.5, rz: 6.2, floorY: 3, ceilY: 13 };
    rooms.push(r0, r1, r2);
    tunnels.push(
      { a: r0, b: r1, w: 3.4, h: 5.5 },
      { a: r1, b: r2, w: 3.0, h: 5.0 }
    );
    skylights.push({ cx: r1.cx, cz: r1.cz, r: 3.4, floorY: r1.floorY, isMain: true });
    rimstoneSpecs.push({ cx: r0.cx, cz: r0.cz, startX: r0.cx - 4, endX: r1.cx - 4, topY: r0.floorY + 2, botY: r1.floorY });
    saltRooms.push(r2);
    // Sloped walkable entrance ramp descending from Hero Kopje Grotto mouth at left (x=3, y=SURF_Y) -> r0 (x=11, y=r0.floorY+2)
    entryRamp = { x0: 3, z0: r0.cz, x1: r0.cx - 4, z1: r0.cz, yTop: SURF_Y, yBot: r0.floorY + 2 };
  }

  // ---------------------------------------------------------------------------
  // 2. Fill Natural Rocky Steppe Bedrock + Cavern Shell Volume (y = 0..SURF_Y)
  // ---------------------------------------------------------------------------
  for (let x = 0; x < SX; x++) {
    for (let z = 0; z < SZ; z++) {
      // Determine if column is near any room/tunnel/ramp (keep cutaway compact & realistic)
      let minDist = 999;
      for (const r of rooms) {
        const d = Math.hypot((x - r.cx) / (r.rx + 3.2), (z - r.cz) / (r.rz + 3.2));
        if (d < minDist) minDist = d;
      }
      if (entryRamp) {
        const t = clamp(((x - entryRamp.x0) * (entryRamp.x1 - entryRamp.x0) + (z - entryRamp.z0) * (entryRamp.z1 - entryRamp.z0))
                        / Math.max(1, Math.pow(entryRamp.x1 - entryRamp.x0, 2) + Math.pow(entryRamp.z1 - entryRamp.z0, 2)), 0, 1);
        const px = entryRamp.x0 + t * (entryRamp.x1 - entryRamp.x0);
        const pz = entryRamp.z0 + t * (entryRamp.z1 - entryRamp.z0);
        const d = Math.hypot(x - px, z - pz) / 5.5;
        if (d < minDist) minDist = d;
      }
      if (minDist > 1.05) continue;

      for (let y = 0; y <= SURF_Y; y++) {
        let mat = B.TUFF;
        if (y === SURF_Y) {
          mat = fbm2(x * 0.16, z * 0.16, seed + 5) > 0.56 ? B.BEDROCK_PAVEMENT : B.STEPPE_GRIT;
        } else if (y >= SURF_Y - 3) {
          mat = ((x * 2 + z + y) % 5 === 0) ? B.ANDESITE : B.DRIPSTONE;
        } else if (((x * 3 + y * 5 + z) % 7) === 0) {
          mat = B.DRIPSTONE;
        }
        set(x, y, z, mat, true);
      }
    }
  }

  // ---------------------------------------------------------------------------
  // 3. Carve Vaulted Organic Chambers & Connecting Tuff Arch Tunnels
  // ---------------------------------------------------------------------------
  for (const r of rooms) {
    const x0 = Math.max(2, Math.floor(r.cx - r.rx - 2));
    const x1 = Math.min(SX - 3, Math.ceil(r.cx + r.rx + 2));
    const z0 = Math.max(2, Math.floor(r.cz - r.rz - 2));
    const z1 = Math.min(SZ - 3, Math.ceil(r.cz + r.rz + 2));
    for (let x = x0; x <= x1; x++) {
      for (let z = z0; z <= z1; z++) {
        const n = (fbm2(x * 0.22, z * 0.22, seed + 101) - 0.5) * 0.28;
        const d = Math.hypot((x - r.cx) / r.rx, (z - r.cz) / r.rz) + n;
        if (d >= 1.0) continue;
        // Vaulted dome profile: steep lower walls + gracefully arched granite ceiling
        const dome = Math.sqrt(Math.max(0, 1.0 - d * d));
        const hCeil = Math.min(SURF_Y - 2, Math.round(r.floorY + 2.6 + (r.ceilY - r.floorY - 2.2) * Math.pow(dome, 0.72)));
        for (let y = r.floorY; y <= hCeil; y++) {
          set(x, y, z, B.AIR);
        }
        // Floor material
        if (r.kind === 'salt') {
          set(x, r.floorY - 1, z, ((x + z) % 3 === 0) ? B.PACKED_MUD : B.TUFF);
        } else {
          set(x, r.floorY - 1, z, ((x + z) % 4 === 0) ? B.PACKED_MUD : B.TUFF);
        }
      }
    }
  }

  // Carve smooth walkable connecting tunnels between rooms (always >= 3b wide, >= 4b tall, <= 1b step grade!)
  for (const tun of tunnels) {
    const steps = 28;
    for (let s = 0; s <= steps; s++) {
      const f = s / steps;
      // Gentle S-curve bend so tunnels feel natural, not straight mine shafts
      const bend = Math.sin(f * Math.PI) * ((hash2(Math.round(tun.a.cx), Math.round(tun.b.cz), seed + 211) - 0.5) * 3.0);
      const dx = tun.b.cx - tun.a.cx, dz = tun.b.cz - tun.a.cz;
      const len = Math.hypot(dx, dz) || 1;
      const px = tun.a.cx + dx * f - (dz / len) * bend;
      const pz = tun.a.cz + dz * f + (dx / len) * bend;
      const fy = Math.round(tun.a.floorY + (tun.b.floorY - tun.a.floorY) * f);
      const rad = Math.ceil(tun.w);
      for (let ox = -rad; ox <= rad; ox++) {
        for (let oz = -rad; oz <= rad; oz++) {
          const d = Math.hypot(ox, oz) / tun.w;
          if (d >= 1.0) continue;
          const arch = Math.round(tun.h * Math.sqrt(Math.max(0, 1.0 - d * d)));
          const gx = Math.round(px + ox), gz = Math.round(pz + oz);
          for (let y = fy; y <= Math.min(SURF_Y - 2, fy + Math.max(3, arch)); y++) {
            set(gx, y, gz, B.AIR);
          }
          // Ensure solid walkable floor directly under tunnel
          if (get(gx, fy - 1, gz) === B.AIR) set(gx, fy - 1, gz, B.TUFF);
        }
      }
    }
  }

  // Carve Grotto Sloped Entry Tunnel (for GROTTO_DEEP_SANCTUARY)
  if (entryRamp) {
    const steps = 24;
    for (let s = 0; s <= steps; s++) {
      const f = s / steps;
      const px = Math.round(entryRamp.x0 + (entryRamp.x1 - entryRamp.x0) * f);
      const pz = Math.round(entryRamp.z0 + (entryRamp.z1 - entryRamp.z0) * f);
      const fy = Math.round(entryRamp.yTop + (entryRamp.yBot - entryRamp.yTop) * f);
      for (let dz = -2; dz <= 2; dz++) {
        const wFactor = 1.0 - Math.abs(dz) / 2.6;
        const head = Math.max(3, Math.round(4.4 * wFactor));
        for (let y = fy; y <= Math.min(SURF_Y + 3, fy + head); y++) {
          set(px, y, pz + dz, B.AIR);
        }
        set(px, fy - 1, pz + dz, Math.abs(dz) <= 1 ? B.PACKED_MUD : B.TUFF);
      }
    }
    // Granite hood arch over grotto tunnel mouth at surface (x=2..5)
    for (let dz = -3; dz <= 3; dz++) {
      for (let y = SURF_Y; y <= SURF_Y + 3; y++) {
        if (Math.abs(dz) >= 2 || y >= SURF_Y + 3) {
          set(entryRamp.x0 + 1, y, entryRamp.z0 + dz, y >= SURF_Y + 2 ? B.ANDESITE : B.DRIPSTONE);
          set(entryRamp.x0 + 2, y, entryRamp.z0 + dz, B.DRIPSTONE);
        }
      }
    }
  }

  // ---------------------------------------------------------------------------
  // 4. Punch Open Sun-Shaft Skylights + Walkable Spiral Terrace Steps + Surface Granite Rim!
  // ---------------------------------------------------------------------------
  const skylightOpenMask = new Set(); // "x,z" columns that MUST stay open to the sky!
  const waterDrops = [];

  for (let si = 0; si < skylights.length; si++) {
    const sk = skylights[si];
    const rOuter = Math.ceil(sk.r + 3);
    for (let ox = -rOuter; ox <= rOuter; ox++) {
      for (let oz = -rOuter; oz <= rOuter; oz++) {
        const x = Math.round(sk.cx + ox), z = Math.round(sk.cz + oz);
        const n = (fbm2(x * 0.31, z * 0.31, seed + 307 + si * 19) - 0.5) * 0.8;
        const dist = Math.hypot(ox, oz) + n;
        if (dist <= sk.r) {
          // Punch cleanly from cavern floor all the way through sky!
          for (let y = sk.floorY; y < SY; y++) set(x, y, z, B.AIR);
          skylightOpenMask.add(`${x},${z}`);
        } else if (sk.isMain && dist <= sk.r + 2.3) {
          // Natural granite boulder rim collar on surface (y = SURF_Y..SURF_Y+2) so skylight reads like a real kopje crater!
          const rimH = dist < sk.r + 1.2 ? (hash2(x, z, seed + 401) > 0.38 ? 2 : 1) : (hash2(x, z, seed + 409) > 0.55 ? 1 : 0);
          for (let h = 1; h <= rimH; h++) {
            set(x, SURF_Y + h, z, h === 2 ? B.ANDESITE : B.DRIPSTONE);
          }
          if (rimH === 2 && hash2(x, z, seed + 419) > 0.65) {
            set(x, SURF_Y + 3, z, B.LICHEN_GOLD);
          } else if (rimH === 0 && hash2(x, z, seed + 421) > 0.82) {
            set(x, SURF_Y + 1, z, B.KOPJE_BERRY_SHRUB);
          }
        }
      }
    }

    if (sk.isMain) {
      // Sunlit central oasis island (rooted_dirt + grotto_moss + grotto_fern) ringed by safe 1b rainwater pool!
      for (let ox = -5; ox <= 5; ox++) {
        for (let oz = -5; oz <= 5; oz++) {
          const x = Math.round(sk.cx + ox), z = Math.round(sk.cz + oz);
          if (get(x, sk.floorY, z) !== B.AIR) continue;
          const d = Math.hypot(ox, oz);
          if (d < 1.95) {
            set(x, sk.floorY - 1, z, B.ROOTED_DIRT);
            set(x, sk.floorY, z, B.GROTTO_MOSS);
            if (d > 0.6 && hash2(x, z, seed + 503) > 0.52) set(x, sk.floorY, z, B.GROTTO_FERN);
          } else if (d < 4.5) {
            set(x, sk.floorY - 2, z, B.WET_TRAVERTINE);
            set(x, sk.floorY - 1, z, B.WATER);
          } else if (d < 5.4) {
            set(x, sk.floorY - 1, z, ((x + z) % 2 === 0) ? B.TRAVERTINE : B.CALCITE);
          }
        }
      }

      // Walkable granite spiral terrace ramp hugging the dome wall from surface down to dome floor!
      // Ensures players can ALWAYS walk cleanly into & out of every main sinkhole without pillaring or taking fall damage!
      const drop = SURF_Y - sk.floorY; // ~10..12 blocks
      const startAng = hash2(si, 555, seed) * Math.PI * 2;
      const rampRad = sk.r + 1.3;
      const totalSteps = drop * 3;
      for (let st = 0; st <= totalSteps; st++) {
        const frac = st / totalSteps;
        const ang = startAng + frac * Math.PI * 1.35;
        const ry = Math.round(SURF_Y - frac * drop);
        const rx = Math.round(sk.cx + Math.cos(ang) * rampRad);
        const rz = Math.round(sk.cz + Math.sin(ang) * rampRad);
        // Carve 3-block headroom + 2-block-wide walkable granite ledge
        for (let dx = -1; dx <= 0; dx++) {
          for (let dz = -1; dz <= 0; dz++) {
            const gx = rx + dx, gz = rz + dz;
            // Don't plug open center skylight
            if (skylightOpenMask.has(`${gx},${gz}`) && ry > sk.floorY + 1) continue;
            set(gx, ry - 1, gz, (ry > SURF_Y - 3) ? B.ANDESITE : B.DRIPSTONE);
            for (let hy = 0; hy <= 3; hy++) {
              if (ry + hy < SY) set(gx, ry + hy, gz, B.AIR);
            }
          }
        }
      }

      // The collar is open where the path comes up: a boulder two blocks high there shut some caverns for good
      const hx = Math.round(sk.cx + Math.cos(startAng) * rampRad), hz = Math.round(sk.cz + Math.sin(startAng) * rampRad);
      for (let dx = -2; dx <= 1; dx++) for (let dz = -2; dz <= 1; dz++) {
        for (let y = SURF_Y + 1; y <= SURF_Y + 3; y++) set(hx + dx, y, hz + dz, B.AIR);
      }

      // Perched mini Red-Leaved Rock Fig on the skylight rim sending pale cave roots down through the roof!
      const figAng = startAng + Math.PI;
      const fx = Math.round(sk.cx + Math.cos(figAng) * (sk.r + 1.2));
      const fz = Math.round(sk.cz + Math.sin(figAng) * (sk.r + 1.2));
      const fy = SURF_Y + 2;
      if (inB(fx, fy + 4, fz)) {
        set(fx, SURF_Y + 1, fz, B.DRIPSTONE);
        set(fx, fy, fz, B.FIG_BARK);
        set(fx, fy + 1, fz, B.FIG_BARK);
        for (let dx = -2; dx <= 2; dx++) for (let dz = -2; dz <= 2; dz++) {
          if (Math.abs(dx) + Math.abs(dz) <= 3 && !skylightOpenMask.has(`${fx + dx},${fz + dz}`)) {
            set(fx + dx, fy + 2, fz + dz, B.FIG_LEAF_SHADE);
          }
          if (Math.abs(dx) + Math.abs(dz) <= 2 && !skylightOpenMask.has(`${fx + dx},${fz + dz}`)) {
            set(fx + dx, fy + 3, fz + dz, B.FIG_LEAF_SUN);
          }
        }
      }
    }

    // Hanging curtains of Rock Fig Cave Roots & Travertine Seep Curtains ringing the skylight ceiling!
    const rootRingR = sk.r + 0.85;
    const rootSlots = sk.isMain ? 10 : 4;
    for (let k = 0; k < rootSlots; k++) {
      const ang = (k / rootSlots) * Math.PI * 2 + hash2(k, si, seed + 601) * 0.4;
      const rx = Math.round(sk.cx + Math.cos(ang) * rootRingR);
      const rz = Math.round(sk.cz + Math.sin(ang) * rootRingR);
      // Find lowest solid ceiling block in this column above cavern floor
      let ceilY = -1;
      for (let y = SURF_Y - 1; y >= sk.floorY + 3; y--) {
        if (isSolidBlock(get(rx, y, rz)) && get(rx, y - 1, rz) === B.AIR) { ceilY = y; break; }
      }
      if (ceilY < 0) continue;
      const isRoot = (k % 3 !== 2);
      const maxLen = isRoot ? (4 + Math.floor(hash2(rx, rz, seed + 613) * 4)) : (1 + Math.floor(hash2(rx, rz, seed + 619) * 2));
      let actualLen = 0;
      for (let i = 1; i <= maxLen; i++) {
        if (get(rx, ceilY - i, rz) !== B.AIR) break;
        // Keep >= 2 blocks headroom above floor so roots never block walking paths
        if (ceilY - i <= sk.floorY + 1) break;
        actualLen = i;
      }
      if (actualLen === 0) continue;
      for (let i = 1; i <= actualLen; i++) {
        let b = B.SEEP_CURTAIN_BODY;
        if (isRoot) b = (i === 1) ? B.CAVE_ROOT_TOP : (i === actualLen ? B.CAVE_ROOT_TIP : B.CAVE_ROOT_MID);
        else b = (i === actualLen) ? B.SEEP_CURTAIN_TIP : B.SEEP_CURTAIN_BODY;
        set(rx, ceilY - i, rz, b);
      }
      waterDrops.push({ x: rx + 0.5, yTop: ceilY - actualLen, yBot: sk.floorY, z: rz + 0.5 });
    }
  }

  // ---------------------------------------------------------------------------
  // 5. Build Stepped Calcite & Travertine Rimstone Pool Cascades + Seep-Cress!
  // ---------------------------------------------------------------------------
  for (const rs of rimstoneSpecs) {
    const tiers = Math.max(3, Math.min(4, rs.topY - rs.botY + 1));
    for (let t = 0; t < tiers; t++) {
      const f = t / Math.max(1, tiers - 1);
      const tcx = Math.round(rs.startX + (rs.endX - rs.startX) * f);
      const tcz = Math.round(rs.cz + Math.sin(f * Math.PI) * 1.4);
      const ty = rs.topY - t; // descending 1 block per crescent tier!
      const rad = 3.2 - t * 0.15;

      for (let ox = -4; ox <= 4; ox++) {
        for (let oz = -4; oz <= 4; oz++) {
          const x = tcx + ox, z = tcz + oz;
          const d = Math.hypot(ox, oz);
          if (d > rad + 1.1) continue;
          // Only carve/place where we are inside or below cavern air
          if (get(x, ty + 2, z) !== B.AIR && get(x, ty + 1, z) !== B.AIR) continue;

          if (d < rad - 0.55) {
            // Shallow 1-block clear rainwater over Wet Travertine bed!
            set(x, ty - 1, z, B.WET_TRAVERTINE);
            set(x, ty, z, B.WATER);
            for (let hy = 1; hy <= 3; hy++) {
              if (get(x, ty + hy, z) === B.WATER || get(x, ty + hy, z) === B.TRAVERTINE || get(x, ty + hy, z) === B.TRAVERTINE_SLAB) {
                set(x, ty + hy, z, B.AIR);
              }
            }
          } else if (d <= rad + 0.55) {
            // Curved retaining dam built from Travertine Rimstone, Travertine Slab & Calcite!
            if (get(x, ty, z) !== B.WATER) {
              set(x, ty - 1, z, B.TRAVERTINE);
              const rim = ((x + z) % 3 === 0) ? B.CALCITE : (((x + z) % 2 === 0) ? B.TRAVERTINE_SLAB : B.TRAVERTINE);
              set(x, ty, z, rim);
              // Place Rimstone Seep-Cress on select full Travertine rim blocks beside water!
              if (rim === B.TRAVERTINE && get(x, ty + 1, z) === B.AIR && hash2(x, z, seed + 709) > 0.72) {
                set(x, ty + 1, z, B.SEEP_CRESS);
              }
            }
          }
        }
      }
    }
  }

  // Whatever one walks down can be walked up again (review R21-15): a step of travertine wherever a ledge, a pool's rim or the
  // path stands two blocks over the floor beside it, one more under a step that itself ends two over the floor, two blocks high in
  // a narrow nook three deep; in a pool a stepping stone under the path, and here and there under a rim.
  for (let y = SURF_Y - 3; y >= 2; y--) {
    for (let x = 1; x < SX - 1; x++) for (let z = 1; z < SZ - 1; z++) {
      const here = get(x, y, z);
      if (here !== B.AIR && here !== B.WATER || get(x, y + 1, z) !== B.AIR || get(x, y + 2, z) !== B.AIR) continue;
      let ledge = false, path = false, walls = 0;
      for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
        const b = get(x + dx, y + 1, z + dz);
        if (isSolidBlock(get(x + dx, y, z + dz))) walls++;
        if (isSolidBlock(b) && isPassable(get(x + dx, y + 2, z + dz)) && isPassable(get(x + dx, y + 3, z + dz))) {
          ledge = true;
          path = path || b === B.DRIPSTONE || b === B.ANDESITE;
        }
      }
      if (!ledge || here === B.WATER && !path && (x + z) % 3 !== 0) continue;
      const nook = walls >= 3 && get(x, y - 1, z) === B.AIR && isSolidBlock(get(x, y - 2, z));
      if (nook) set(x, y - 1, z, B.TRAVERTINE);
      if (nook || isSolidBlock(get(x, y - 1, z))) set(x, y, z, B.TRAVERTINE);
    }
  }

  // ---------------------------------------------------------------------------
  // 6. Populate Kitum-Style Salt-Lick Galleries (Pillars, Stumps, Crusts, Veins & Cave Art!)
  // ---------------------------------------------------------------------------
  const saltPillars = [];
  const murals = [];
  for (let sri = 0; sri < saltRooms.length; sri++) {
    const sr = saltRooms[sri];
    // Embed sparkling Kitum Salt Veins in the surrounding cool Tuff walls!
    for (let x = Math.floor(sr.cx - sr.rx - 2); x <= Math.ceil(sr.cx + sr.rx + 2); x++) {
      for (let z = Math.floor(sr.cz - sr.rz - 2); z <= Math.ceil(sr.cz + sr.rz + 2); z++) {
        for (let y = sr.floorY; y <= sr.ceilY; y++) {
          if (get(x, y, z) !== B.TUFF) continue;
          const adjAir = get(x + 1, y, z) === B.AIR || get(x - 1, y, z) === B.AIR || get(x, y, z + 1) === B.AIR || get(x, y, z - 1) === B.AIR;
          if (adjAir && hash3(x, y, z, seed + 809) > 0.74) {
            set(x, y, z, B.SALT_VEIN);
          }
        }
      }
    }

    // Place 3 sculpted floor-to-ceiling Salt-Lick Pillars + 1 tusk-scoured stump!
    const pillarOffsets = [
      { dx: -2, dz: -2, stump: false },
      { dx:  2, dz: -1, stump: false },
      { dx:  1, dz:  2, stump: false },
      { dx: -1, dz:  2, stump: true  },
    ];
    for (const po of pillarOffsets) {
      const px = Math.round(sr.cx + po.dx), pz = Math.round(sr.cz + po.dz);
      if (get(px, sr.floorY, pz) !== B.AIR || !isSolidBlock(get(px, sr.floorY - 1, pz))) continue;
      if (po.stump) {
        set(px, sr.floorY, pz, B.SALT_PILLAR_STUMP);
        saltPillars.push({ x: px, y: sr.floorY, z: pz, height: 1, stump: true });
      } else {
        // Find exact solid ceiling directly overhead!
        let ceilY = -1;
        for (let y = sr.floorY + 3; y <= sr.ceilY + 1; y++) {
          if (isSolidBlock(get(px, y, pz))) { ceilY = y; break; }
        }
        if (ceilY < sr.floorY + 3) continue;
        set(px, sr.floorY, pz, B.SALT_PILLAR_BASE);
        for (let y = sr.floorY + 1; y < ceilY - 1; y++) set(px, y, pz, B.SALT_PILLAR_MID);
        set(px, ceilY - 1, pz, B.SALT_PILLAR_TOP);
        saltPillars.push({ x: px, y: sr.floorY, z: pz, height: ceilY - sr.floorY, stump: false });
      }

      // Ring each pillar base with sparkling Mineral Salt Crusts (thin / thick / cluster)!
      for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) {
        if (!dx && !dz) continue;
        const cx = px + dx, cz = pz + dz;
        if (get(cx, sr.floorY, cz) === B.AIR && isSolidBlock(get(cx, sr.floorY - 1, cz)) && hash2(cx, cz, seed + 823) > 0.42) {
          const r = hash2(cx, cz, seed + 829);
          set(cx, sr.floorY, cz, r > 0.68 ? B.SALT_CRUST_CLUSTER : (r > 0.35 ? B.SALT_CRUST_THICK : B.SALT_CRUST_THIN));
        }
      }
    }

    // Place 1 sheltered Ancient Ochre Cave Painting flush against a solid back wall block!
    const muralMotifs = [B.ROCK_ART_ELAND, B.ROCK_ART_ELEPHANT, B.ROCK_ART_GIRAFFE];
    const motif = muralMotifs[Math.floor(hash2(sri, 881, seed) * muralMotifs.length)];
    let placedMural = false;
    for (let z = Math.max(2, Math.floor(sr.cz - sr.rz)); z <= Math.floor(sr.cz - 2) && !placedMural; z++) {
      const mx = Math.round(sr.cx);
      const my = sr.floorY + 2;
      if (get(mx, my, z) === B.AIR && isSolidBlock(get(mx, my, z - 1))) {
        set(mx, my, z, motif);
        murals.push({ x: mx, y: my, z, facing: '+z', motif });
        placedMural = true;
      }
    }
  }

  // ---------------------------------------------------------------------------
  // 7. Walkability Verification BFS (Surface Entry -> Every Chamber!)
  // ---------------------------------------------------------------------------
  // Pick surface entry point: either main sinkhole rim/ramp start OR grotto entry mouth
  let startNode = null;
  if (entryRamp) {
    startNode = [entryRamp.x0, entryRamp.yTop, entryRamp.z0];
  } else {
    // Find top walkable tile on first main sinkhole rim/ramp
    const sk0 = skylights[0];
    outer:
    for (let rad = Math.ceil(sk0.r); rad <= Math.ceil(sk0.r + 3); rad++) {
      for (let ox = -rad; ox <= rad; ox++) for (let oz = -rad; oz <= rad; oz++) {
        const x = Math.round(sk0.cx + ox), z = Math.round(sk0.cz + oz);
        for (let y = SURF_Y; y >= sk0.floorY; y--) {
          if (isPassable(get(x, y, z)) && isPassable(get(x, y + 1, z)) && isStandable(get(x, y - 1, z))) {
            startNode = [x, y, z];
            break outer;
          }
        }
      }
    }
  }

  const visited = new Set();
  const key3 = (x, y, z) => (y * SZ + z) * SX + x;
  if (startNode) {
    const q = [startNode];
    visited.add(key3(startNode[0], startNode[1], startNode[2]));
    const dirs = [[1,0],[-1,0],[0,1],[0,-1]];
    let qi = 0;
    while (qi < q.length) {
      const [cx, cy, cz] = q[qi++];
      for (const [dx, dz] of dirs) {
        const nx = cx + dx, nz = cz + dz;
        if (nx < 1 || nx >= SX - 1 || nz < 1 || nz >= SZ - 1) continue;
        // Standard MC player movement: step up +1, walk level 0, step down -1 or drop -2 (or splash into water!)
        for (const dy of [1, 0, -1, -2]) {
          const ny = cy + dy;
          if (ny < 1 || ny >= SY - 2) continue;
          const k = key3(nx, ny, nz);
          if (visited.has(k)) continue;
          const feet = get(nx, ny, nz);
          const head = get(nx, ny + 1, nz);
          const below = get(nx, ny - 1, nz);
          if (isPassable(feet) && isPassable(head) && isStandable(below)) {
            visited.add(k);
            q.push([nx, ny, nz]);
            break;
          }
        }
      }
    }
  }

  // Check every room has reachable walkable floor tiles!
  let roomsReached = 0;
  for (const r of rooms) {
    let hit = false;
    for (let ox = -3; ox <= 3 && !hit; ox++) for (let oz = -3; oz <= 3 && !hit; oz++) {
      for (let dy = -1; dy <= 3 && !hit; dy++) {
        if (visited.has(key3(Math.round(r.cx + ox), r.floorY + dy, Math.round(r.cz + oz)))) hit = true;
      }
    }
    if (hit) roomsReached++;
  }

  // Count block palette totals
  const counts = {};
  for (let i = 0; i < grid.length; i++) {
    const b = grid[i];
    if (b === B.AIR) continue;
    counts[b] = (counts[b] || 0) + 1;
  }

  return {
    archetype, seed, SX, SY, SZ, SURF_Y,
    grid, carvedShell,
    rooms, skylights, saltPillars, murals, waterDrops, entryRamp,
    walkable: {
      startNode,
      reachableTiles: visited.size,
      roomsReached,
      totalRooms: rooms.length,
      ok: roomsReached === rooms.length,
    },
    counts,
  };
}

// =============================================================================
// CLI Verifier & Golden Exporter
// =============================================================================
function verifySeeds() {
  const errs = [];
  let totalChecked = 0;
  for (const arch of ARCHETYPES) {
    for (let s = 1; s <= 10; s++) {
      const seed = s * 137 + ARCHETYPES.indexOf(arch) * 997;
      const c = generateCavern(arch, seed);
      totalChecked++;
      if (!c.walkable.ok) {
        errs.push(`${arch} seed=${seed}: only reached ${c.walkable.roomsReached}/${c.walkable.totalRooms} rooms`);
      }
      // Verify every skylight center is strictly open to sky!
      for (const sk of c.skylights) {
        for (let y = sk.floorY + 1; y < c.SY; y++) {
          const b = c.grid[(y * c.SZ + Math.round(sk.cz)) * c.SX + Math.round(sk.cx)];
          if (b !== B.AIR) {
            errs.push(`${arch} seed=${seed}: skylight center blocked at y=${y} by block ${b}`);
            break;
          }
        }
      }
      // Verify every mural has a solid backing block at z - 1
      for (const m of c.murals) {
        const back = c.grid[(m.y * c.SZ + (m.z - 1)) * c.SX + m.x];
        if (!isSolidBlock(back)) errs.push(`${arch} seed=${seed}: floating mural at (${m.x},${m.y},${m.z})`);
      }
      // Verify salt pillars exist in every cavern
      if (c.saltPillars.length < 2) {
        errs.push(`${arch} seed=${seed}: too few salt pillars (${c.saltPillars.length})`);
      }
      // Verify travertine rimstone & water exist
      if ((c.counts[B.TRAVERTINE] || 0) < 10 || (c.counts[B.WATER] || 0) < 15) {
        errs.push(`${arch} seed=${seed}: missing rimstone/water`);
      }
    }
  }
  if (errs.length) {
    console.error(`CHECK FAIL (${errs.length} issues across ${totalChecked} caverns):\n` + errs.map(e => '  - ' + e).join('\n'));
    process.exit(1);
  }
  console.log(`CHECK PASS: ${totalChecked}/${totalChecked} caverns verified (100% walkable surface->all rooms, 0 blocked skylights, 0 floating murals!)`);
}

if (require.main === module) {
  const cmd = process.argv[2] || 'check';
  if (cmd === 'check') {
    verifySeeds();
  } else if (cmd === 'export-golden') {
    verifySeeds();
    const outPath = path.join(__dirname, '..', 'savanna', 'src', 'main', 'resources', 'data', 'antcolonies', 'rocky_steppe', 'kopje_caverns_layouts.json');
    const samples = [];
    for (const arch of ARCHETYPES) {
      for (let s = 1; s <= 4; s++) {
        const seed = s * 137 + ARCHETYPES.indexOf(arch) * 997;
        const c = generateCavern(arch, seed);
        // Simple FNV-1a fingerprint of full 3D grid for Java 1:1 parity test!
        let fp = 2166136261 >>> 0;
        for (let i = 0; i < c.grid.length; i++) {
          fp ^= c.grid[i];
          fp = Math.imul(fp, 16777619) >>> 0;
        }
        samples.push({
          archetype: arch,
          seed,
          dims: [c.SX, c.SY, c.SZ],
          surface_y: c.SURF_Y,
          rooms: c.rooms.length,
          skylights: c.skylights.length,
          salt_pillars: c.saltPillars.length,
          murals: c.murals.length,
          walkable_tiles: c.walkable.reachableTiles,
          grid_fnv1a: fp.toString(16).padStart(8, '0'),
        });
      }
    }
    const spec = {
      generator: 'tools/kopje_caverns_shape.js',
      biome: 'antcolonies:kopje_caverns',
      parent_surface_biome: 'antcolonies:rocky_steppe',
      structure_grid: {
        spacing_chunks: 10,
        separation_chunks: 5,
        approx_per_500b_steppe: '3 to 5 caverns',
        placement_rule: 'If within 24 blocks of a Hero Kopje Grotto, use GROTTO_DEEP_SANCTUARY and link a walkable ramp from the grotto floor; otherwise use SUN_CASCADE_SYSTEM (60%) or TWIN_SINKHOLE_CROSSING (40%) as standalone granite-rimmed Sun-Shaft Sinkholes.'
      },
      anti_reseal_contract: [
        'Keep CaveRoof.java & entrances.json blocking random vanilla caves/ravines so the savanna stays flat and clean.',
        'Place KopjeCavernStructure in structure stage (after terrain & carvers) so its skylights pierce the surface intentionally.',
        'DryGround, SteppeFloraFeature, and RockPools must skip columns inside a cavern skylight opening mask so entrances are never re-capped.'
      ],
      block_palette: BLOCK_ID_MAP,
      golden_samples: samples,
    };
    fs.writeFileSync(outPath, JSON.stringify(spec, null, 2) + '\n');
    console.log(`EXPORTED GOLDEN SPEC -> ${outPath} (${samples.length} verified golden cavern samples)`);
  }
}

module.exports = { generateCavern, B, BLOCK_ID_MAP, ARCHETYPES };
