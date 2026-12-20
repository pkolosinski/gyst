import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { PingSection } from './modules/ping'
import './App.css'

const queryClient = new QueryClient()

function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <main>
        <PingSection />
      </main>
    </QueryClientProvider>
  )
}

export default App
