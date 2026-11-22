import { useCallback, useRef } from "react";

export function useRequisicaoAtual() {
  const ultima = useRef(0);
  return useCallback(() => {
    const esta = ++ultima.current;
    return () => esta === ultima.current;
  }, []);
}
