# 📋 Relatório de Auditoria de Código e Arquitetura - MSpyCollector

Este documento contém o diagnóstico de código, segurança, desempenho e status das implementações do projeto **MSpyCollector**.

---

## 🟢 1. Status das Implementações Recentes

| Funcionalidade / Correção | Status | Descrição |
| :--- | :---: | :--- |
| **Compatibilidade de Build (Gradle 9.6.0 + AGP 9.5.3)** | ✅ Concluído | Incompatibilidade com a API `InternalProblems` resolvida. |
| **Geração do APK Debug (`app-debug.apk`)** | ✅ Concluído | Compilação finalizada sem erros (`BUILD SUCCESSFUL in 6s`). |
| **Instalação e Permissões** | ✅ Concluído | App instalado no celular; permissões e Serviço de Acessibilidade ativados. |
| **Comunicação com Backend HTTP** | ✅ Concluído | Testado envio de payload JSON com resposta `{"success": true}` da API. |
| **Controle de Versão Git** | ✅ Concluído | Commits realizados na branch `fix-apiclient`. |

---

## 🔒 2. Diagnóstico de Segurança e Privacidade

### ⚠️ A. Tráfego em Texto Claro (HTTP vs HTTPS)
* **Achado:** A constante `BASE_URL` em `ApiClient.java` utiliza protocolo não criptografado: `http://192.168.0.162:3001/api`.
* **Risco:** Dados sensíveis (SMS, histórico de chamadas, contatos, localização e mensagens capturadas do WhatsApp/Telegram) trafegam sem criptografia na rede local.
* **Recomendação:** Migrar a API para `HTTPS` ou adicionar uma `network_security_config.xml` para permissão em desenvolvimento.

### ⚠️ B. Armazenamento do Token de Autenticação
* **Achado:** O token JWT é armazenado via `SharedPreferences` padrão em modo `MODE_PRIVATE` (`"auth_token"`).
* **Recomendação:** Utilizar `EncryptedSharedPreferences` da biblioteca **Jetpack Security** (`androidx.security:security-crypto`).

---

## ⚡ 3. Diagnóstico de Desempenho e Concorrência

### 🚨 A. Chamada HTTP Síncrona na Thread Principal de Acessibilidade
* **Achado:** Em `AccessibilityCollectorService.java`:
  ```java
  apiClient.sendData("/data/apps", payload);
  ```
  O método `sendData()` realiza uma chamada HTTP síncrona/bloqueante (`execute()`).
* **Risco:** O evento de acessibilidade roda na **Main Thread (UI Thread)** do dispositivo. Chamadas síncronas de rede travam a interface e podem gerar erro de **ANR (Application Not Responding)**.
* **Recomendação:** Executar requisições de rede assincronamente usando `enqueue()` do OkHttp ou um `ExecutorService`.

### 🚨 B. Exibição de `Toast` em Threads Secundárias
* **Achado:** Na classe `CollectorService.java`, métodos executados dentro de threads de fundo chamam `Toast.makeText(this, ..., Toast.LENGTH_SHORT).show()`.
* **Risco:** `Toast.makeText` exige um `Looper` ativo. Em threads sem Looper, lança `RuntimeException`.
* **Recomendação:** Redirecionar os Toasts para a Main Thread com `new Handler(Looper.getMainLooper()).post(...)` ou usar apenas logs com `Logcat`.

---

## 🏗️ 4. Arquitetura e Manutenibilidade

### ⚠️ A. Leitura de Localização (Cache vs Tempo Real)
* **Achado:** O método `collectLocation()` utiliza `getLastKnownLocation()`.
* **Recomendação:** Integrar o `FusedLocationProviderClient` da **Google Play Services Location** para capturar a posição em tempo real.

### ⚠️ B. Gerenciamento de Cursores e Recursos
* **Achado:** Em `collectSms()`, `collectCalls()` e `collectContacts()`, o fechamento dos cursores é feito ao final dos loops.
* **Recomendação:** Utilizar blocos `try-with-resources` ou bloco `finally` para evitar vazamentos de memória (*Cursor Leak*).

---

## 📊 Matriz de Ações Recomendadas

| Item | Área | Gravidade | Ação Recomendada |
| :--- | :--- | :---: | :--- |
| **1** | Acessibilidade | 🛑 Alta | Tornar requisições HTTP do `AccessibilityCollectorService` assíncronas. |
| **2** | UI / Toasts | 🛑 Alta | Envolver chamadas de Toast em `Handler(Looper.getMainLooper())`. |
| **3** | Segurança | ⚠️ Média | Configurar `usesCleartextTraffic` ou migrar para `HTTPS`. |
| **4** | Recursos | 🟡 Baixa | Usar `try-with-resources` para fechamento de cursores de banco de dados. |
| **5** | Localização | 🟡 Baixa | Implementar `FusedLocationProviderClient`. |

---
*Relatório salvo no projeto em 23/12/2026.*
