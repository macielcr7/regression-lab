import { randomBytes } from 'node:crypto'
import { writeFileSync } from 'node:fs'

const names = ['RL_BROWSER_SECRET', 'RL_SERVICE_SECRET', 'RL_READ_SECRET', 'RL_GRAFANA_PASSWORD',
  'RL_VIEWER_PASSWORD', 'RL_TESTER_PASSWORD', 'RL_ADMIN_PASSWORD', 'RL_GUEST_PASSWORD',
  'REGRESSION_LAB_DATABASE_PASSWORD', 'REGRESSION_LAB_RABBITMQ_PASSWORD']
const settings = names.map(key => `${key}=${randomBytes(24).toString('hex')}`).join('\n')
writeFileSync(new URL('../.env.local', import.meta.url), settings + '\n', { flag: 'wx', mode: 0o600 })
console.log('Credenciais locais criadas em .env.local. Guarde o arquivo fora do Git.')
