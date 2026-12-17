import { defineConfig } from 'orval'

export default defineConfig({
  gyst: {
    input: '../contracts/openapi.yaml',
    output: {
      target: 'src/generated/api.ts',
      client: 'fetch',
    },
  },
})
