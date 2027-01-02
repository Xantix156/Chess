export class MatchSearchLoop {
  constructor(useCases, events, { schedule = (callback, delay) => setTimeout(callback, delay), clear = timer => clearTimeout(timer), makeId = () => crypto.randomUUID() } = {}) {
    Object.assign(this, { useCases, events, schedule, clear, makeId });
    this.active = false; this.version = 0;
  }

  async start(playerId) {
    if (this.active) return;
    this.active = true; this.cancelling = false; this.playerId = playerId; this.requestId = this.makeId();
    const version = ++this.version;
    this.events.waiting();
    await this.poll(version);
  }

  async poll(version) {
    if (!this.active || version !== this.version) return;
    this.inFlight = this.useCases.search(this.playerId, this.requestId);
    const result = await this.inFlight;
    if (version !== this.version) return;
    if (result.error) { await this.failed(result.error); return; }
    this.requestId = result.search.requestId;
    if (result.search.status === 'MATCHED') {
      this.stop(); await this.events.found(result.search); return;
    }
    if (!this.cancelling) this.timer = this.schedule(() => this.poll(version), 1500);
  }

  async cancel() {
    if (!this.active || this.cancelling) return;
    const version = this.version;
    this.cancelling = true; this.clear(this.timer);
    await this.inFlight;
    if (!this.active) return;
    const result = await this.useCases.cancel(this.requestId);
    if (version !== this.version) return;
    if (result.error) {
      this.cancelling = false; this.events.error(result.error.message);
      this.timer = this.schedule(() => this.poll(this.version), 1500); return;
    }
    this.stop();
    if (result.search?.status === 'MATCHED') await this.events.found(result.search);
    else this.events.cancelled();
  }

  async failed(error) {
    const version = this.version;
    const result = await this.useCases.cancel(this.requestId);
    if (version !== this.version) return;
    this.stop();
    if (result.search?.status === 'MATCHED') await this.events.found(result.search);
    else this.events.error(error.message);
  }

  stop() { this.clear(this.timer); this.active = false; this.version++; }
}
