# Teste Manual do APK

## Problema
App não está rodando (bateria 0%, sem dados enviados).

## Solução: Testar manualmente

### Opção 1: Via ADB (se tiver cabo USB)

1. Conecte celular ao PC via USB
2. Habilite depuração USB no celular
3. No PC:
```bash
adb devices
adb shell am start -n com.mspy.collector/.MainActivity
adb logcat -s "CollectorService"
```

### Opção 2: Via App de Terminal no Celular

1. Instale app Termux no celular (Play Store)
2. Dentro do Termux, rode:
```bash
am start -n com.mspy.collector/.MainActivity
logcat -s "CollectorService" | grep -i "collect\|send\|error"
```

### Opção 3: Teste Simplificado (sem código)

**No celular:**
1. Configurações > Apps > System Service
2. **Forçar parada**
3. Depois: **Armazenamento** > **Limpar dados** (remove estado)
4. **Desinstalar** e **reinstalar** APK
5. **Abrir** via launcher (deve ter ícone agora)
6. Dar permissões
7. Verificar **Bateria** após 2 minutos

### Opção 4: Build de Teste com Logs

Adicionar logs visíveis no código antes de buildar:
- Toast messages
- Notificações persistentes
- Arquivo de log local

## Próximo Passo

Qual opção prefere?
