# PC-01 — Android Core Architecture & Database
**Proposta v1.0 | 2026-12-04 | documentação somente | aprovação de implementação pendente**

Base imutável PC-P0: commit 16083faf60b6355bc15cd2a821d59bce743e92a7a107f5c3c747f674be30a008. Respeitar AGENTS.md, ARCHITECTURE, DATABASE, ROADMAP, ENGINEERING-STANDARD, QUALITY-GATE. Android nativo pessoal, operador único, local, USD, português, sem servidor, cloud, Google Play, pagamentos externos ou iOS. MIT 6.005: contratos/invariantes/testes; Harvard CS50: simplicidade, abstração, validação; Yale UX: interface compreensível e acessível; Android Developers: local source of truth/UDF. Referências educacionais, sem certificação.

## 1. Entregável e exclusões
Projeto Gradle compilável com uma Activity Compose Material 3, tela de estado da base local e leitura de resumo vazio; ViewModel/StateFlow; Room versão 1 com 14 entidades; operações internas de domínio transacionais e fixtures sintéticas; testes unitários, instrumentados, persistência e CI. Nenhum cadastro comercial operacional, foto/câmera, PDF, pagamento real, backup exportável, biometria, dashboard final, notificações, assinatura release ou distribuição. Não criar dados sintéticos no banco de uso normal; fixtures restritas aos testes. PC-02 a PC-07 entregam os fluxos finais; PC-01 valida contratos e persistência de base, não homologação final do app.

## 2. Toolchain candidata e pré-condições
Proposta conservadora (não alegação de versões mais recentes): JDK 17, Gradle 8.13, AGP 8.13.2, Kotlin e plugin Compose compiler 2.2.21, KSP 2.2.21-2.0.5 (KSP2), Room 2.8.4, Compose BOM 2025.10.01 candidata, compileSdk/targetSdk 36, minSdk 26 provisório (Android 8+; validar versão real do aparelho antes de congelar). Kotlin/JVM target 17. App ID candidato com.printium.consign, versionCode 1, versionName 0.1.0; validar unicidade e fixar antes de instalação real. Dependências permitidas: AndroidX core-ktx, activity-compose, lifecycle-viewmodel-compose/lifecycle-runtime-compose, Compose UI/Foundation/Material3, Room runtime/ktx/compiler/testing, coroutines, JUnit4, AndroidX test runner/core/ext-junit, Compose UI test. Sem Hilt, Retrofit, Firebase, analytics, serviços pagos, bibliotecas de PDF ou cloud. Fixar TODAS as versões transitivas/ações por lock e verificação; resolver matriz real em CI, conferir CVEs e checksums; se versão incompatível/insegura, registrar proposta de alteração antes de prosseguir, não usar versão dinâmica. Não pressupor que o conjunto já compila. Referências: https://developer.android.com/build/releases/agp-8-13-0-release-notes ; https://developer.android.com/jetpack/androidx/releases/room ; https://github.com/google/ksp/releases ; https://developer.android.com/develop/ui/compose/bom ; https://developer.android.com/topic/architecture/recommendations . Validar modelo Android, API e quota CI; se não houver dispositivo, somente homologação automatizada parcial.

## 3. Arquitetura e contratos
UI -> ViewModel -> CoreRepository -> DAO/Room -> Flow UI. Single app module, composição manual de dependências; Application cria singleton de DB em contexto app, executa I/O fora main thread. Erros tipados (invalid input, duplicate conflict, insufficient stock, unresolved count, closed visit, storage failure). Sem DAO exposto à UI. Validar no domínio e em transação; SQL parametrizado via Room; índices e FKs; sem destructive migration, main-thread queries, REPLACE em registros históricos ou exportação de dados automática.
CoreScreen apresenta estado inicial/vazio, status local, resumo em USD de somente registros existentes e erro recuperável; não simular vendas reais. Strings PT-BR, sem cor como único sinal, alvos de toque >=48dp, sem clipping com fonte 200%, sem permissões de rede/câmera/armazenamento nesta etapa. UTC epoch millis + LocalDate ISO em storage, timezone configurável default America/New_York; UI MM/DD/YYYY e USD en-US.
    
## 4. Schema v1 — 14 tabelas
Preservar o modelo lógico PC-P0; detalhes abaixo são refinamento proposto.
| Tabela | Identidade e vínculos | Invariantes |
|---|---|---|
| products | UUID PK, skuNormalized UNIQUE, name/category/variant, photoId FK nullable | priceCents >=0, costCents nullable, active, SKU normalizado e não vazio |
| photos | UUID PK, relativePath UNIQUE, mime, sha256 | metadados somente; sem importação de fotos nesta etapa |
| merchants | UUID PK, name/contact/address, commissionBps, visitDay, active | 0..10000 bps, dia 1..7 |
| stands | UUID PK, merchantId FK, normalizedCode UNIQUE, capacity, installedDate, active | capacidade positiva; inativação não apaga histórico |
| locations | UUID PK, type, standId FK UNIQUE nullable | exatamente uma central (ID fixo e validação transacional), STAND exige stand; 1 local/stand |
| stock_movements | UUID PK, eventId UNIQUE, productId FK, from/toLocationId FK nullable, qty, type, occurredAt, referenceId, reason, reversalOf nullable FK | qty>0, origem/destino distintos, tipo coerente, reversão vinculada única; append-only |
| stock_balances | PK(locationId,productId), FKs, qty | >=0; saldo projetado do ledger |
| visits | UUID PK, standId FK, periodStart/End, status, createdAt | início <= fim, OPEN/CLOSED/REVERSED; no máximo uma OPEN por stand e períodos confirmados sem sobreposição |
| count_lines | PK(visitId,productId), FKs, expected/counted/sold/lost/damaged/returned/unresolved qty | contagem reconciliada; sem fechamento com divergência ou sobra sem explicação |
| settlements | UUID PK, visitId FK UNIQUE, period, commissionBps, gross/adjustment/tax/commission/printiumDue cents, status, confirmedAt | snapshot imutável após confirmar; reversão com status e eventos compensatórios auditados |
| sale_lines | UUID PK, settlementId/productId FK, SKU/name snapshot, qty, price/cost/discount/net cents | uma linha por produto no acerto v1; custo nullable; histórico congelado |
| payments | UUID PK, settlementId FK, amountCents, method, paidAt, reference, reversalOf FK nullable UNIQUE | amount>0; reversão integral vinculada, sem duplicação |
| audit_events | UUID PK, operationId UNIQUE, entity, action, timestamp, reason, requestDigest, resultRef | registro de idempotência, sem PII em logs, operação atômica |
| settings | singleton PK, schemaVersion, locale, timezone, defaultCommissionBps, backup preferences | defaults PT-BR, USD, 3000; backup futuro |
Todos FKs de histórico RESTRICT/NO ACTION, índices sobre colunas filhas e consultas por stand/período/produto. Inicialização transacional da central e settings sem conteúdo comercial. Room exportSchema=true, JSON v1 versionado. Schema constraints suportadas pelo Room (PK/FK/UNIQUE); regras CHECK adicionais que Room não represente serão aplicadas nos métodos de escrita e testadas, sem alegar enforcement SQL inexistente. Não expor escrita direta ao app. Versão inicial não tem migração de versão anterior; testar abertura/reabertura e identidade do schema; migrações reais obrigatórias quando versão 2 existir. Nenhuma alteração destrutiva.

## 5. Regras de domínio
Quantidades inteiras Long, não negativas no saldo, checked arithmetic, limite de capacidade do stand. Entrada inicial de produção cria movimento central; entrega/retorno/transferência ajusta duas localizações atomicamente; vendas/perda/avaria saem do local com tipo explícito. Estoque total = entradas - saídas externas, transferências conservam total. Repetição mesmo operationId e payload normalizado devolve resultado original; payload diferente gera conflito; audit + movimentos + saldos + acerto em uma transação. Operações concorrentes serializadas pelo Room; não usar check-then-write fora da transação. Não editar/excluir eventos confirmados.
Conferência: congelar saldo esperado na visita; no fechamento revalidar saldo atual (se movimento intermediário, exigir nova contagem). expected = counted + sold + lost + damaged + returned + unresolved, para contagem feita após retirada identificada e antes de reposição; diferenças positivas sem explicação bloqueiam (ex.: counted > expected). Devolução retorna ao central, perda/avaria sai do estoque vendável; saída por venda confirmada apenas. Reposição é operação posterior, não venda. Um acerto por visita, não sobrepor períodos, status fechado não pode fechar de novo.
Dinheiro: Long centavos USD; qty*unitPrice e somas com overflow verificado; desconto >=0 <= bruto; base = soma líquidos das linhas; tax separado (não entra na comissão); HALF_UP por acerto via BigInteger ou divisão segura, comissão = round(base*bps/10000), Printium = base - comissão. $100.00 -> $30.00/$70.00; $0.05 -> $0.02/$0.03; 0% e 100% válidos. Tax não calculado automaticamente; política fiscal ainda pendente. Quantidade, preço, custo, comissão e nome/SKU snapshot. Não tratar custo desconhecido como zero. Receita não é recebido; pagamento positivo manual, soma líquida de pagamentos menos reversões; saldo assinado (excesso visível). Sem reembolso real. PC-01 suporta reversão integral de pagamento e cancelamento integral de acerto apenas com pagamentos líquidos zero, motivo explícito e movimento de retorno de unidades vendidas somente se devolução física confirmada e capacidade permitir; divergência/sem devolução bloqueia cancelamento de estoque e exige revisão futura PC-04. Perdas/avarias e transferências independentes não são revertidas por cancelamento financeiro. Estornos parciais de mercadorias e descontos operacionais avançados em PC-04; preservar valores históricos e validar regras finais de impostos, perdas e taxas antes de uso comercial.

## 6. Escopo exato proposto — 42 caminhos
Todos novos, em futura feature/pc-01-android-core baseada nesta documentação aprovada, não em main desatualizada. Este arquivo de escopo não conta como implementação. Nenhum caminho adicional sem aprovação, incluindo artefatos de lock adicionais se a ferramenta exigir. Arquivos gerados de build não entram no Git. Wrapper JAR oficial com checksum verificável; script python apenas validação CI.
### Build e reprodutibilidade (13)
- `.gitignore`
- `settings.gradle.kts`
- `build.gradle.kts`
- `gradle.properties`
- `gradle/libs.versions.toml`
- `gradle/wrapper/gradle-wrapper.properties`
- `gradle/wrapper/gradle-wrapper.jar`
- `gradlew`
- `gradlew.bat`
- `gradle/verification-metadata.xml`
- `app/gradle.lockfile`
- `app/build.gradle.kts`
- `app/proguard-rules.pro`

### Android e interface mínima (9)
- `app/src/main/AndroidManifest.xml`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values/themes.xml`
- `app/src/main/res/xml/backup_rules.xml`
- `app/src/main/res/xml/data_extraction_rules.xml`
- `app/src/main/java/com/printium/consign/ConsignApplication.kt`
- `app/src/main/java/com/printium/consign/MainActivity.kt`
- `app/src/main/java/com/printium/consign/ui/CoreScreen.kt`
- `app/src/main/java/com/printium/consign/ui/CoreViewModel.kt`

### Domínio e persistência (10)
- `app/src/main/java/com/printium/consign/domain/Money.kt`
- `app/src/main/java/com/printium/consign/domain/StockRules.kt`
- `app/src/main/java/com/printium/consign/domain/SettlementRules.kt`
- `app/src/main/java/com/printium/consign/domain/OperationResult.kt`
- `app/src/main/java/com/printium/consign/data/Entities.kt`
- `app/src/main/java/com/printium/consign/data/Daos.kt`
- `app/src/main/java/com/printium/consign/data/ConsignDatabase.kt`
- `app/src/main/java/com/printium/consign/data/DatabaseProvider.kt`
- `app/src/main/java/com/printium/consign/data/CoreRepository.kt`
- `app/schemas/com.printium.consign.data.ConsignDatabase/1.json`

### Testes e CI (10)
- `app/src/test/java/com/printium/consign/domain/MoneyTest.kt`
- `app/src/test/java/com/printium/consign/domain/StockRulesTest.kt`
- `app/src/test/java/com/printium/consign/domain/SettlementRulesTest.kt`
- `app/src/androidTest/java/com/printium/consign/data/SyntheticFixtures.kt`
- `app/src/androidTest/java/com/printium/consign/data/CoreRepositoryTest.kt`
- `app/src/androidTest/java/com/printium/consign/data/DatabasePersistenceTest.kt`
- `app/src/androidTest/java/com/printium/consign/ui/CoreScreenTest.kt`
- `.github/workflows/pc-01-quality-gate.yml`
- `scripts/verify-pc01.py`
- `docs/PC-01-HOMOLOGATION.md`

## 7. Matriz de homologação PC-01 (10 gates, não substitui PC-07)
| Gate | Evidência obrigatória |
|---|---|
| G01 Build | wrapper checksum, dependências fixadas, :app:assembleDebug, lintDebug sem erros; APK de teste identificado, não release |
| G02 Domínio catálogo/schema | 14 tabelas, FK/UNIQUE, SKU duplicado, inativação preserva referência |
| G03 Estoque | entrada, transferência, saldo insuficiente, capacidade, conservação e reconciliação ledger |
| G04 Consignação | visita/contagem sintética, perdas/avarias/retorno separados, sobra e divergência bloqueiam, reposição não venda |
| G05 USD | $100 e $0.05, 0/100%, desconto, tax separado, overflow, custo ausente, snapshots |
| G06 Acerto | transação fecha uma vez, parcial/excesso, reversão de pagamento e cancelamento dentro das restrições; sem PDF real |
| G07 Integridade | replay igual/conflitante, corrida, rollback injetado, FKs, schema exportado, reabertura; nenhuma migração anterior fictícia |
| G08 Offline | manifest sem INTERNET, emulador com rede desativada comprovada, persistência após reabertura/recriação; teste físico do núcleo separado |
| G09 Segurança | sem credenciais/dados reais, app-private, backup automático desativado, nenhum arquivo exportado; backup protegido completo adiado PC-06 |
| G10 UX | Compose testes de vazio/erro/resumo, acessibilidade semântica, fonte 200%, teste físico básico pelo proprietário; fluxo completo/assinatura/upgrade PC-07 |
Mínimo de cenários planejados: MoneyTest 12, StockRulesTest 10, SettlementRulesTest 14, CoreRepositoryTest 18, DatabasePersistenceTest 6, CoreScreenTest 6 = 66 casos lógicos distintos; parametrizações podem aumentar resultados. Não contar testes ausentes ou ignorados; nomes e evidência de cada cenário no relatório. Executar em emulador API 26 e 36 quando imagens disponíveis; se indisponível, registrar bloqueio, não baixar padrão. G08/G10 físicos dependem de dispositivo e aprovação de instalação de APK de teste; até lá 10/10 PC-01 não declarado. Quality Gate final de PC-07 continua pendente.

## 8. CI e recuperação
Workflow push/PR na feature, permissions contents:read, ações fixadas por SHA validado, sem secrets, sem pull_request_target, sem publicação externa. Jobs: validate (allowlist, wrapper, manifest, lock, secret patterns); build-lint-unit; instrumented matrix (Room real, Compose, API 26/36 e modo offline em teste); aggregate (always, falha se qualquer job obrigatório não success, relatórios JUnit/lint e SHA256 do APK debug; retenção curta de artefatos sintéticos). Comandos ./gradlew --no-daemon :app:assembleDebug :app:lintDebug :app:testDebugUnitTest e :app:connectedDebugAndroidTest. Não modificar regras de branch ou gastar quota paga. Sem dados reais. Em caso de falha, corrigir apenas caminhos aprovados, preservar testes, registrar commit e resultados. Rollback branch isolada via revert revisado; banco de CI descartável; sem instalação/upgrade real nesta etapa sem autorização. Não apagar banco de usuário. Checklist de documentação, mudanças e evidências em PC-01-HOMOLOGATION.md.
    
## 9. Decisões pendentes antes da implementação/uso real
Confirmar API/modelo Android (minSdk 26 proposta), aceitação toolchain e caminhos, orçamento/quota CI zero adicional, applicationId, método de instalação de teste; política de sales tax, descontos, perda, taxas, restituições e recibos antes da PC-04 real. Não contratar serviço. Aprovação explícita dos 42 caminhos e escopo antes de implementar. Nenhum código, CI ou APK executado neste documento.
