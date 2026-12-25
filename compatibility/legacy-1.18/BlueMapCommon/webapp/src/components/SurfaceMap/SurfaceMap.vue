<template>
  <section class="surface-map">
    <button class="surface-map-toggle" @click="open = !open">{{ open ? "Hide surface map" : "Show surface map" }}</button>
    <div v-if="open" class="surface-map-panel">
      <canvas ref="canvas" width="256" height="256" aria-label="2D surface map"></canvas>
      <div class="surface-map-legend"><span class="generated"></span> Generated <span class="preview"></span> Preview <span class="unavailable"></span> Unavailable</div>
      <small>{{ statusText }}</small>
    </div>
  </section>
</template>
<script>
export default {
  name: "SurfaceMap",
  data() { return { open: true, samples: [], statusText: "Loading surface data…", timer: null }; },
  mounted() {
    this.loadTile();
    const events = this.$bluemap?.events;
    if (events) { this.events = events; events.addEventListener("bluemapCameraMoved", this.loadTile); events.addEventListener("bluemapMapChanged", this.loadTile); }
    this.timer = window.setInterval(this.loadTile, 2000);
  },
  beforeUnmount() {
    this.events?.removeEventListener("bluemapCameraMoved", this.loadTile);
    this.events?.removeEventListener("bluemapMapChanged", this.loadTile);
    if (this.timer) window.clearInterval(this.timer);
  },
  methods: {
    endpoint() {
      const map = this.$bluemap?.mapViewer?.map;
      if (map?.data?.mapDataRoot) return `${map.data.mapDataRoot}/surface/tiles/0/0.json`;
      return `${window.__BLUEMAP_SURFACE_BASE__ || "/maps/demo"}/surface/tiles/0/0.json`;
    },
    async loadTile() {
      try {
        const response = await fetch(this.endpoint(), { cache: "no-store" });
        if (!response.ok) throw new Error(`HTTP ${response.status}`);
        const data = await response.json();
        this.samples = data.samples || [];
        const generated = this.samples.filter(s => s.status === "generated").length;
        const preview = this.samples.filter(s => s.status === "preview").length;
        this.statusText = `${generated} generated · ${preview} preview · ${this.samples.length} samples`;
        this.draw();
      } catch (error) { this.samples = []; this.statusText = `Backend unavailable (${error.message})`; this.draw(); }
    },
    draw() {
      const canvas = this.$refs.canvas; if (!canvas) return;
      const context = canvas.getContext("2d"); context.clearRect(0, 0, 256, 256);
      for (const sample of this.samples) {
        const x = Math.floor(sample.x / 16) * 16, z = Math.floor(sample.z / 16) * 16;
        context.fillStyle = sample.status === "generated" ? heightColor(sample.height) : sample.status === "preview" ? "#a78bfa" : "#374151";
        context.fillRect(x, z, 16, 16);
      }
      context.strokeStyle = "rgba(255,255,255,.25)";
      for (let i = 0; i <= 256; i += 16) { context.beginPath(); context.moveTo(i, 0); context.lineTo(i, 256); context.stroke(); context.beginPath(); context.moveTo(0, i); context.lineTo(256, i); context.stroke(); }
    }
  }
};
function heightColor(height) { const value = Math.max(0, Math.min(1, (height + 64) / 448)); return `hsl(${210 - value * 170}, 70%, ${28 + value * 42}%)`; }
</script>
<style scoped>
.surface-map { position: fixed; right: 1rem; bottom: 1rem; pointer-events: auto; z-index: 10001; color: white; font: 12px sans-serif; }
.surface-map-toggle { background: rgba(20,20,20,.92); border: 1px solid #777; border-radius: 4px; color: white; padding: .45rem .7rem; cursor: pointer; }
.surface-map-panel { margin-top: .4rem; padding: .5rem; width: 270px; background: rgba(20,20,20,.94); border-radius: 4px; }
canvas { display: block; width: 256px; height: 256px; image-rendering: pixelated; border: 1px solid #777; }
.surface-map-legend { display: flex; gap: .35rem; align-items: center; margin: .4rem 0; }
.surface-map-legend span { width: .7rem; height: .7rem; display: inline-block; }
.generated { background: #4caf50; } .preview { background: #a78bfa; } .unavailable { background: #374151; }
small { color: #bbb; }
</style>
