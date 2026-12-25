import { createContext, Fragment, type ReactNode, useContext, useEffect, useState } from 'react';
import { Row, Sub, TextLink } from './components/ui';

type Fields = Map<string, unknown>;
const Store = createContext(new Map<string, Fields>());
const Form = createContext<{ fields: Fields; discard: () => void }>({ fields: new Map(), discard: () => {} });

/**
 * 쓰다가 나간 글을 기억한다. 웹의 뒤로 가기는 막고 물어볼 수 없어서, 묻는 대신 다시 열었을 때 이어서 쓰게 한다.
 * shortcut: 앱을 새로 켜거나 새로고침하면 사라진다. 그때도 남아야 하면 기기에 저장한다.
 */
export function DraftsProvider({ children }: { children: ReactNode }) {
  const [store] = useState(() => new Map<string, Fields>());
  return <Store.Provider value={store}>{children}</Store.Provider>;
}

/** 양식 하나. 이름이 같으면 쓰다 만 글을 이어서 쓴다. */
export function DraftForm({ name, children }: { name: string; children: ReactNode }) {
  const store = useContext(Store);
  const [fields] = useState(() => store.get(name) ?? new Map<string, unknown>());
  const [attempt, setAttempt] = useState(0);
  const [restored, setRestored] = useState(fields.size > 0);
  useEffect(() => { store.set(name, fields); }, [store, name, fields]);
  const discard = () => {
    fields.clear();
    setRestored(false);
  };
  return (
    <Form.Provider value={{ fields, discard }}>
      <Restored.Provider value={restored ? () => { discard(); setAttempt((n) => n + 1); } : undefined}>
        <Fragment key={attempt}>{children}</Fragment>
      </Restored.Provider>
    </Form.Provider>
  );
}

const Restored = createContext<(() => void) | undefined>(undefined);

/** 쓰다 만 글을 불러왔을 때만 보인다. */
export function RestoredNote() {
  const startOver = useContext(Restored);
  return startOver && <Row><Sub>쓰다 만 내용을 불러왔어요.</Sub><TextLink label="새로 쓰기" onPress={startOver} /></Row>;
}

/** 보냈으면 더는 이어 쓸 것이 없다. */
export const useDiscardDraft = () => useContext(Form).discard;

/** 나갔다 와도 남는 useState. restore는 그 사이 바뀐 것을 맞출 때 쓴다. */
export function useDraft<T>(field: string, initial: T, restore: (saved: T) => T = (saved) => saved) {
  const { fields } = useContext(Form);
  const [start] = useState(initial);
  const [value, setValue] = useState<T>(() => (fields.has(field) ? restore(fields.get(field) as T) : start));
  useEffect(() => {
    if (value === start) fields.delete(field);
    else fields.set(field, value);
  }, [fields, field, value, start]);
  return [value, setValue] as const;
}
