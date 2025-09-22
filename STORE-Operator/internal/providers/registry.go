package providers

import (
	"fmt"
	"sync"
)

var (
	mu       sync.RWMutex
	handlers = make(map[string]ProviderHandler)
)

func Register(name string, handler ProviderHandler) {
	mu.Lock()
	defer mu.Unlock()
	handlers[name] = handler
}

func Get(name string) (ProviderHandler, error) {
	mu.RLock()
	defer mu.RUnlock()
	h, ok := handlers[name]
	if !ok {
		return nil, fmt.Errorf("no handler registered for type %q", name)
	}
	return h, nil
}
