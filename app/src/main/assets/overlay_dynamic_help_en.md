# Dynamic Overlay Builder — User Guide (V10)

The Dynamic Overlay Builder lets you design telemetry text without writing a shell script. It uses the existing aa-proxy-rs overlay renderer and the existing `overlay.json` layout file. Live measurements come from a REST or WebSocket client, an existing event topic, or a fixed text field.

## 1. Quick start

1. Open **Overlay → Dynamic Overlay Builder → Add field**. New fields start empty. No real or example RPM, temperature, or speed is assumed.
2. Choose a field type and set its label, source, key, unit, decimals and fallback. Test values are optional.
3. Choose **Generate text → preview**. This creates styled text in the normal Overlay Editor **locally only**.
4. Choose **Save overlay** to write the normal `overlay.json` through the existing `PUT /overlay` API.
5. Enable Overlay and reconnect Android Auto if required by the existing overlay configuration. Send actual data through the selected source. Use **Refresh received values** to inspect the most recently received REST/WS data.

For an explicit demonstration, choose **Load OBD example**. Its sample values are *test-only* and are never interpreted as real measured values.

## 2. Data-source types

| Type | Placeholder | Source of values | New token required? |
|---|---|---|---|
| Dynamic REST / WS | `{{ws.overlay.obd.rpm:0 \| —}}` | `POST /overlay/data` or `/ws/overlay` | Yes (`OVERLAY_DATA_TOKEN`) |
| Existing WS topic | `{{ws.obd.rpm:0 \| —}}` | Legacy topic/event system | No additional token |
| Static text | A literal string | The layout itself | No |

The prefix `ws.overlay.` is reserved for V9+ dynamic API data. The older `ws.obd.*` topic namespace is unchanged. Existing scripts sending topics through `/raw-topic-data` or the legacy `/ws` endpoint can continue to do so.

### Builder fields

- **Type:** Which data pipeline supplies the field.
- **Label:** Text before the value, such as `Engine RPM`.
- **Source ID:** A logical publisher, e.g. `obd`, `esp32`, or `sensor1` (lowercase letters, digits, underscores, hyphens; 1–48 characters).
- **Field key:** The value inside that source, such as `rpm`, `coolant_temp_c`, or `speed_kmh` (same naming rules).
- **Test value (optional):** Used only for a local preview or an explicit test request. It is empty by default. It does **not** become a permanent default value on the proxy.
- **Decimals:** Numeric display precision, from 0 to 6.
- **Unit / suffix:** Text after the value, such as ` rpm`, ` °C`, or ` %`.
- **Fallback:** What the renderer shows when the value is unavailable, missing, null, or expired; commonly `—`.
- **Color:** Text color in the generated overlay markup (styled color rendering may require a compatible TTF font).

## 3. Sample, live, waiting and stale — what is actually shown?

**WAITING** means the Builder has not observed a value for that field. With a fallback of `—`, an unset RPM field appears as `Engine RPM: —` in the preview rather than a fictional number.

**SAMPLE** means you explicitly entered a test value, or selected **Load OBD example**. The sample can help with layout design but is not read from the vehicle and is not stored as a live measurement.

**LIVE** means a value was returned by the most recent `GET /overlay/data` request and its TTL had not expired then. Browser values are an on-demand status snapshot, not a continuously connected telemetry feed. Use **Refresh received values** to obtain newer measurements.

**STALE** means an observed field has passed its own TTL. The preview shows the configured fallback. A stale field is not silently replaced with a test/sample value. The legacy `Existing WS topic` pipeline is not inspected by the new REST status endpoint, so its live state is not shown there.

### Test buttons

- **Generate text → preview:** Edits the local overlay text; does not upload or save the layout.
- **Save overlay:** Writes the existing `overlay.json` with the current layout, fonts and positioning.
- **Send example REST update:** Sends **only fields with explicitly filled test values**. Empty test values are not sent.
- **Refresh received values:** Uses the configured token to fetch the current values, per-field TTL and freshness.
- **Copy REST / WS example:** Generates sample code. A blank test field appears as JSON `null` **as a placeholder**; replace that with actual sensor data before sending production updates.

## 4. REST ingestion

Set an environment variable in the running aa-proxy-rs service:

```sh
OVERLAY_DATA_TOKEN='your-long-random-token-at-least-16-characters'
```

Set the same OVERLAY_DATA_TOKEN in your client shell before running the curl examples. Do not commit the token.

How to inject it depends on the device's init/service configuration. Do not put it in the public JavaScript, committed repository, URL query parameters or `overlay.json`. The API refuses data until a sufficiently long token is configured.

```sh
curl -X POST 'http://DEVICE_IP/overlay/data' \
  -H "Authorization: Bearer ${OVERLAY_DATA_TOKEN:?Set OVERLAY_DATA_TOKEN first}" \
  -H 'Content-Type: application/json' \
  -d '{"source":"obd","values":{"rpm":2500},"ttl_ms":3000}'
```

To inspect received fields:

```sh
curl 'http://DEVICE_IP/overlay/data' -H "Authorization: Bearer ${OVERLAY_DATA_TOKEN:?Set OVERLAY_DATA_TOKEN first}"
```

The response retains V9-compatible `source`, `values`, `age_ms`, `ttl_ms`, `fresh` properties and adds a `fields` object. Each `fields.<key>` has its own `age_ms`, `ttl_ms` and `fresh` status. Only currently fresh values appear under `values`.

## 5. WebSocket ingestion

```js
const socket = new WebSocket('ws://DEVICE_IP/ws/overlay');
socket.addEventListener('open', () => {
  socket.send(JSON.stringify({type: 'auth', token: 'YOUR_TOKEN'}));
});
socket.addEventListener('message', ({data}) => {
  const response = JSON.parse(data);
  if (response.type === 'authenticated') {
    socket.send(JSON.stringify({
      type: 'update', source: 'obd',
      values: {rpm: 2500}, ttl_ms: 3000
    }));
  }
});
```

For continuous telemetry, send subsequent `type: 'update'` messages whenever measurements arrive. REST and WebSocket update the **same** in-memory store. Browser WebSocket clients authenticate with the first message because they cannot set arbitrary `Authorization` headers.

## 6. Partial updates — why this matters

**Before V10 (V9):** Each update replaced the complete set of values for a source. For example:

```json
{"source":"obd","values":{"rpm":2500,"coolant_temp_c":86},"ttl_ms":3000}
```

followed by:

```json
{"source":"obd","values":{"rpm":2600},"ttl_ms":3000}
```

would have removed `coolant_temp_c` from the source entirely.

**In V10:** New data **merges by field**, not by replacing the source. RPM becomes 2600; coolant is preserved until its own TTL expires. This helps integrations where RPM arrives at 10 Hz but coolant arrives only once per second. You no longer need to buffer and resend every sensor in every message.

**Each field has its own TTL.** Updating coolant does not refresh RPM's expiry. Suppose at time 0 you send RPM 2500 with TTL 3000 ms. At time 1.5 s you send coolant 86 with TTL 5000 ms. At time 3.1 s, RPM falls back to `—` while coolant remains fresh (assuming no more updates). This prevents old values from appearing live merely because another sensor is still active.

Sending JSON `null` as a field value deliberately makes that field unavailable for rendering (it uses the configured fallback). A field may also expire naturally without any update. A source can hold at most 32 fields; attempting to add a 33rd field is rejected without partially applying the update.

## 7. Existing scripts and overlay.json compatibility

Old generators can still atomically write `/dev/shm/overlay.json` (e.g. write a temporary file and rename it). The renderer still polls this layout during overlay video processing and resolves both new and old placeholders.

**Avoid two concurrent writers:** If your existing shell script rewrites the overlay file every 250 ms, it will overwrite a layout saved from the Builder. This is a last-writer-wins conflict, not a REST failure. Choose which system owns layout writes. REST/WS *data* updates, in contrast, do **not** rewrite the file.

`/dev/shm` is memory-backed, so its contents are lost after a device reboot. A persistent `overlay_text_path` is required for layouts that should survive reboot. External REST/WS telemetry lives in RAM and must be sent again after process restart. Existing `ws.*` events, battery placeholders, and script-based layouts continue to function.

## 8. Limits and safety

- The new REST/WS API requires an opt-in token of at least 16 characters.
- At most 32 dynamic sources, with 32 fields per source.
- Source and field keys: 1–48 safe lowercase characters, digits, `_` or `-`.
- REST/WS messages: 16 KiB; string values: 256 bytes; no arrays or nested objects.
- Allowed TTL: 250–60,000 ms. It applies independently to each updated field.
- The renderer escapes external values to protect styled overlay markup.
- Do not expose the unauthenticated legacy management surface to the public internet. Protect device networking separately; this token only gates the new data endpoints.

**Important:** This V10 change adds no need for shell scripts. The Builder owns the visual layout, while your OBD reader, app or microcontroller sends only measurements through REST/WS.
