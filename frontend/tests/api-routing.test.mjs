import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { stripTypeScriptTypes } from 'node:module';
import axios from 'axios';

for (const deployed of [false, true]) {
 test(deployed ? 'routes deployed requests and credentials to the correct services' : 'preserves the local /api proxy', async () => {
  const storage = () => { const data = new Map(); return {getItem: k => data.get(k) ?? null, setItem: (k,v) => data.set(k,v), removeItem: k => data.delete(k)}; };
  globalThis.localStorage = storage(); globalThis.sessionStorage = storage();
  const env = deployed ? {VITE_ACCOUNT_API_URL:'https://account.example/api', VITE_CATALOG_API_URL:'https://catalog.example/api', VITE_ORDER_API_URL:'https://order.example/api'} : {};
  const requests = [];
  const original = axios.defaults.adapter;
  axios.defaults.adapter = async config => {
    requests.push(config);
    return {status:200, statusText:'OK', headers:{}, config, data: config.url === '/auth/me' ? {id:1, username:'demo'} : {items:[]}};
  };
  try {
    let source = await readFile(new URL('../src/api/ecommerceApi.ts', import.meta.url), 'utf8');
    source = source.replace("from 'axios'", 'from ' + JSON.stringify(import.meta.resolve('axios'))).replaceAll('import.meta.env', JSON.stringify(env));
    const api = await import('data:text/javascript;base64,' + Buffer.from(stripTypeScriptTypes(source) + '\n// ' + deployed).toString('base64'));
    await api.registerUser({name:'demo', email:'demo@example.test', password:'test-only'});
    await api.authenticate('demo','test-only');
    await api.getProducts();
    await api.getCart(1); await api.addCartItem(1,2,1); await api.removeCartItem(1,2);
    await api.checkoutCart(1); await api.getOrders(1); await api.deleteOrder(1);
    assert.deepEqual(requests.map(r => r.baseURL), deployed ? ['https://account.example/api','https://account.example/api','https://catalog.example/api', ...Array(6).fill('https://order.example/api')] : Array(9).fill('/api'));
    assert.equal(requests[0].headers.get('Authorization'), undefined);
    assert.equal(requests[2].headers.get('Authorization'), undefined);
    for (const i of [1,3,4,5,6,7,8]) assert.match(requests[i].headers.get('Authorization'), /^Basic /);
    api.clearAuth(); await api.getCart(1);
    assert.equal(requests.at(-1).headers.get('Authorization'), undefined);
  } finally { axios.defaults.adapter = original; }
 });
}
