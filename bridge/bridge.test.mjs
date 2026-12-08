import assert from 'node:assert/strict';
import { test } from 'node:test';
import { claudeArgs, createBridge, runClaude } from './bridge.mjs';

const TOKEN = 'x'.repeat(40);

async function withBridge(options, run) {
  const server = createBridge({ token: TOKEN, ...options });
  await new Promise((done) => server.listen(0, '127.0.0.1', done));
  const url = `http://127.0.0.1:${server.address().port}/ask`;
  const ask = (body, token = TOKEN) =>
    fetch(url, { method: 'POST', headers: { authorization: `Bearer ${token}` }, body: JSON.stringify(body) });
  try {
    await run(ask);
  } finally {
    server.close();
  }
}

test('refuses a wrong token without running anything', async () => {
  let runs = 0;
  await withBridge({ ask: async () => (runs++, {}) }, async (ask) => {
    assert.equal((await ask({ text: 'hi' }, 'nope')).status, 401);
  });
  assert.equal(runs, 0);
});

test('rejects a short token', () => {
  assert.throws(() => createBridge({ token: 'short', ask: async () => ({}) }));
});

test('answers, and continues the conversation only for a while', async () => {
  const resumed = [];
  let time = 0;
  const ask = async (_text, resume) => {
    resumed.push(resume);
    return { result: 'ok', session_id: `s${resumed.length}` };
  };
  await withBridge({ ask, now: () => time }, async (post) => {
    assert.deepEqual(await (await post({ text: 'one' })).json(), { answer: 'ok' });
    await post({ text: 'two' });
    await post({ text: 'three', fresh: true });
    time += 11 * 60_000;
    await post({ text: 'four' });
  });
  assert.deepEqual(resumed, [undefined, 's1', undefined, undefined]);
});

test('passes on an error from Claude, such as a usage limit', async () => {
  await withBridge({ ask: async () => ({ is_error: true, result: 'limit reached' }) }, async (ask) => {
    const response = await ask({ text: 'hi' });
    assert.equal(response.status, 502);
    assert.deepEqual(await response.json(), { error: 'limit reached' });
  });
});

test('rejects empty and oversized questions', async () => {
  await withBridge({ ask: async () => ({}) }, async (ask) => {
    assert.equal((await ask({ text: '  ' })).status, 400);
    assert.equal((await ask({ text: 'a'.repeat(9_000) })).status, 413);
  });
});

test('only listed tools are allowed, and nothing is prompted for', () => {
  const args = claudeArgs({ allowed: ['mcp__a__read'], model: 'haiku' });
  assert.equal(args[args.indexOf('--allowedTools') + 1], 'ToolSearch,mcp__a__read');
  assert.equal(args[args.indexOf('--permission-mode') + 1], 'dontAsk');
  assert.equal(args[args.indexOf('--tools') + 1], 'ToolSearch');
  assert.ok(!args.includes('--resume'));
});

test('sends the question on stdin', async () => {
  const echo = 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.stringify({result:s})))';
  const result = await runClaude([], '--dangerous', { command: [process.execPath, '-e', echo, '--'] });
  assert.equal(result.result, '--dangerous');
});
