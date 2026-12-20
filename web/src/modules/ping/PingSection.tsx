import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { ulid } from 'ulid'
import { deletePing, listPings, upsertPing } from '../../generated/api'

const pingsKey = ['pings'] as const

type PingChange =
  | { kind: 'create' | 'toggle'; id: string; label: string; done: boolean }
  | { kind: 'delete'; id: string }

export function PingSection() {
  const [label, setLabel] = useState('')
  const queryClient = useQueryClient()
  const pings = useQuery({
    queryKey: pingsKey,
    queryFn: async ({ signal }) => {
      const { data, status } = await listPings({ signal })
      if (status !== 200 || !Array.isArray(data)) throw new Error('Could not load pings')
      return data
    },
    networkMode: 'always',
    refetchOnReconnect: true,
    retry: false,
  })
  const change = useMutation({
    mutationFn: async (change: PingChange) => {
      const { status } =
        change.kind === 'delete'
          ? await deletePing(change.id)
          : await upsertPing(change.id, {
              label: change.label,
              done: change.done,
              updatedAt: new Date().toISOString(),
            })
      if (status !== 200) throw new Error('Could not confirm the change')
    },
    networkMode: 'always',
    retry: false,
    onSuccess: (_, change) => {
      if (change.kind === 'create') setLabel('')
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: pingsKey }),
  })
  const canEdit = pings.isSuccess && !pings.isFetching && !change.isPending

  return (
    <section aria-labelledby="pings-title">
      <h1 id="pings-title">Pings</h1>

      {pings.isError && (
        <div className="connection">
          <p role="alert">
            <strong>Disconnected from the server.</strong> Changes are disabled until you reconnect.
            {pings.data && ' Showing the last loaded list.'}
          </p>
          <button type="button" disabled={pings.isFetching} onClick={() => void pings.refetch()}>
            Retry connection
          </button>
        </div>
      )}

      <form
        className="ping-form"
        onSubmit={(event) => {
          event.preventDefault()
          const trimmedLabel = label.trim()
          if (!canEdit || !trimmedLabel) return
          change.mutate({ kind: 'create', id: ulid(), label: trimmedLabel, done: false })
        }}
      >
        <label htmlFor="ping-label">New ping</label>
        <input
          id="ping-label"
          value={label}
          disabled={!canEdit}
          onChange={(event) => setLabel(event.currentTarget.value)}
        />
        <button type="submit" disabled={!canEdit || !label.trim()}>
          Add ping
        </button>
      </form>

      {change.isError && (
        <p role="alert">Could not confirm the change. Check the list before trying again.</p>
      )}
      {pings.isPending && <p role="status">Loading pings…</p>}
      {pings.isSuccess && pings.data.length === 0 && <p>No pings yet.</p>}

      {!!pings.data?.length && (
        <ul className="ping-list">
          {pings.data.map((ping) => (
            <li key={ping.id}>
              <label>
                <input
                  type="checkbox"
                  checked={ping.done}
                  disabled={!canEdit}
                  onChange={(event) =>
                    change.mutate({
                      kind: 'toggle',
                      id: ping.id,
                      label: ping.label,
                      done: event.currentTarget.checked,
                    })
                  }
                />
                {ping.label}
              </label>
              <button
                type="button"
                aria-label={`Remove ${ping.label}`}
                disabled={!canEdit}
                onClick={() => change.mutate({ kind: 'delete', id: ping.id })}
              >
                Remove
              </button>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
