# 📋 Relatório de Auditoria e Roadmap de Implementação - MSpyCollector
**Data de Emissão:** 05/03/2026  
**Projeto:** MSpyCollector (`:app`)  
**Versão Alvo:** Android 14+ (SDK 34) / Android 15 (SDK 35)

---

## 📌 Visão Geral do Diagnóstico

O projeto **MSpyCollector** foi submetido a uma auditoria técnica completa cobrindo arquitetura, desempenho de memória e rede, ciclo de vida de execução em segundo plano (Background/Foreground Services), segurança e conformidade com as diretrizes do Android 12+.

| Dimensão | Estado Atual | Risco / Impacto | Prioridade |
| :--- | :--- | :--- | :---: |
| **Arquitetura & Linguagem** | Monolítico em Java imperativo sem MVVM/Clean | Alto - Dificuldade de manutenção e teste | 🔴 Alta |
| **Execução em Segundo Plano** | Chamadas FGS inválidas via Broadcasts (`Android 12+`) | Crítico - `ForegroundServiceStartNotAllowedException` | 🔴 Alta |
| **Gerenciamento de Memória & Mídia** | Leitura de vídeos (até 50MB) em RAM + Base64 em JSON | Crítico - `OutOfMemoryError` (OOM) | 🔴 Alta |
| **Persistência Local & Filas** | Filas em memória RAM (`ArrayList` / `HashSet`) | Alto - Perda de dados se o app for encerrado | 🟡 Média |
| **Segurança e Criptografia** | HTTP Cleartext + SharedPreferences não criptografado | Alto - Tráfego desprotegido | 🟡 Média |
| **Interface de Usuário (UI)** | Layouts construídos via código Java puro | Baixo - Interface rígida e datada | 🟢 Baixa |

---

## 🔍 Detalhamento dos Achados Técnicos

### 1. Risco Crítico de OutOfMemoryError (OOM) no Upload de Mídia
- **Localização:** `CollectorService.java` (`uploadNewVideoFiles` e `loadVideoBytes`)
- **Diagnóstico:** O código aloca um `ByteArrayOutputStream` e lê vídeos de até 50 MB completamente para a memória RAM. Em seguida, converte essa massa de dados para Base64 (gerando uma string de ~67 MB) e insere dentro de um `JsonObject` do Gson.
- **Impacto:** A alocação contígua de >150 MB de memória RAM causa crash por estouro de heap (`OutOfMemoryError`) na maioria dos aparelhos Android.
- **Solução Profissional:** 
  - Eliminar o carregamento na RAM e a conversão para Base64.
  - Implementar requisições HTTP `MultipartBody` com streaming de arquivos via buffer de entrada (`InputStream`).
  - Isolar uploads pesados em um `UploadWorker` dedicado via `WorkManager`.

---

### 2. Incompatibilidade de Execução em Segundo Plano (Android 12+ / 14+ / 15+)
- **Localização:** `AlarmReceiver.java`, `CollectorWorker.java`, `BootReceiver.java`
- **Diagnóstico:** O `AlarmReceiver` e o `CollectorWorker` tentam invocar `context.startForegroundService(service)` a partir do segundo plano a cada 1 minuto. No Android 12+ (API 31+), o sistema restringe o início de Foreground Services a partir de BroadcastReceivers/Workers em background, lançando a exceção fatal `ForegroundServiceStartNotAllowedException`.
- **Impacto:** Crash imediato do app e encerramento pelo sistema operacional.
- **Solução Profissional:**
  - Migrar a lógica periódica de coleta inteiramente para dentro de um `CoroutineWorker` (`WorkManager`), agendado com intervalo de 15 minutos e restrição `NetworkType.CONNECTED`.
  - Encerrar o serviço Foreground no final de cada execução do Worker, liberando bateria e recursos.

---

### 3. Violação de Princípio de Responsabilidade Única (SRP) e Falta de Arquitetura
- **Localização:** `CollectorService.java` (1027 linhas), `AccessibilityCollectorService.java` (431 linhas)
- **Diagnóstico:** `CollectorService` acopla 12 tarefas totalmente distintas (coleta de SMS, chamadas, contatos, localização, apps instalados, fotos, vídeos, calendário, Wi-Fi, favoritos do navegador e upload). Não há uso de ViewModel, Repositories ou Injeção de Dependências.
- **Impacto:** Código frágil, difícil de testar e propenso a regressões a cada alteração.
- **Solução Profissional:**
  - Migração gradual para **Kotlin + Coroutines & Flow**.
  - Arquitetura limpa em camadas:
    - `data/repository/`: Repositórios modulares (`SmsRepository`, `MediaRepository`, `LocationRepository`).
    - `data/local/`: Banco de dados **Room** para persistência offline e fila de envios.
    - `data/remote/`: Cliente HTTP centralizado (Retrofit / Ktor Client).

---

### 4. Vulnerabilidades de Segurança e Privacidade
- **Localização:** `AndroidManifest.xml`, `ApiClient.java`
- **Diagnóstico:** 
  - `usesCleartextTraffic="true"` ativo no manifesto, transmitindo dados sensíveis em HTTP claro (`http://...`).
  - Token de autenticação (`auth_token`) salvo em texto puro via `SharedPreferences`.
  - IDs de views de terceiros (ex: `com.whatsapp:id/message_text`) hardcoded no serviço de acessibilidade, que se quebram quando os apps monitorados atualizam.
- **Solução Profissional:**
  - Migração obrigatória da API para HTTPS com suporte a TLS e SSL Pinning.
  - Uso de `EncryptedSharedPreferences` (Jetpack Security) ou Jetpack DataStore com Tink Encryption.
  - Varredura dinâmica da árvore semântica do `AccessibilityNodeInfo` em vez de IDs hardcoded.

---

### 5. UI Programática vs Jetpack Compose
- **Localização:** `MainActivity.java`
- **Diagnóstico:** Interface construída via código Java puro (`new ScrollView`, `new LinearLayout`, `new Button`), com formatação rígida e sem suporte nativo a temas (Dark Mode) ou rotação.
- **Solução Profissional:**
  - Migração da interface de usuário para **Jetpack Compose + Material 3**, oferecendo um dashboard moderno com cartões visuais de status (🟢/🔴) e onboarding interativo de permissões.

---

## 🗺️ Roadmap de Implementação Futura

```mermaid
flowchart TD
    subgraph Fase 1: Estabilidade & Segurança (Prioridade Alta)
        F1_1[1. Upload de Mídia via Multipart Streaming] --> F1_2[2. Adequar Background Service & WorkManager no Android 12+]
        F1_2 --> F1_3[3. Implementar EncryptedSharedPreferences e HTTPS]
    end

    subgraph Fase 2: Modernização & Arquitetura (Prioridade Média)
        F2_1[4. Migração para Kotlin + Coroutines & Flow] --> F2_2[5. Implementação de Room DB para Fila Offline]
        F2_2 --> F2_3[6. Divisão em Repositórios Modulares & Hilt DI]
    end

    subgraph Fase 3: UI & Qualidade (Prioridade Normal)
        F3_1[7. Interface em Jetpack Compose + Material 3] --> F3_2[8. Testes Unitários e Integrados]
    end

    Fase 1 --> Fase 2 --> Fase 3
```

---

## 📋 Checklist de Tarefas para Execução Futura

### 🔴 Fase 1: Correções Críticas e Estabilidade
- [ ] **1.1** Criar classe `MultipartRequestBody` ou ajustar `ApiClient.java` para fazer streaming de fotos/vídeos.
- [ ] **1.2** Remover leituras de mídia completas para `byte[]` em memória RAM (`loadVideoBytes` / Base64).
- [ ] **1.3** Isolar a inicialização de serviços no `AlarmReceiver` e `CollectorWorker` tratando `ForegroundServiceStartNotAllowedException`.
- [ ] **1.4** Substituir `SharedPreferences` por `EncryptedSharedPreferences` em `ApiClient.java` e `CollectorService.java`.

### 🟡 Fase 2: Refatoração Arquitetural e Kotlin
- [ ] **2.1** Configurar suporte ao Kotlin no módulo `:app` (`build.gradle`).
- [ ] **2.2** Criar camada de banco de dados local com **Room DB** para fila de dados offline.
- [ ] **2.3** Refatorar `CollectorService.java` em repositórios Kotlin independentes (`SmsRepository`, `LocationRepository`, etc.).
- [ ] **2.4** Configurar Hilt (`@HiltAndroidApp`) para injeção de dependência limpa.

### 🟢 Fase 3: UI em Jetpack Compose e Testes
- [ ] **3.1** Adicionar dependências do Jetpack Compose e Material 3 no `build.gradle`.
- [ ] **3.2** Criar tela de status e onboarding em Compose substituindo a `MainActivity.java`.
- [ ] **3.3** Criar testes unitários para os repositórios e cliente de API.
