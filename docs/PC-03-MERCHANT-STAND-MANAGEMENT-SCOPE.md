# PC-03 — Merchant & Stand Management
Planejamento v1.0 | 2026-12-05 | Escopo proposto para aprovação
PRINTIUM 3D CONSIGN — Android nativo offline-first, operador único, PT-BR/USD.

## 1. Base congelada
Commit 2e358814b3483a553e08b91c3f44fea152f4a14deee90a02f2dac46bf2907f9c, PC-02 [run 47533048469](https://github.com/PrintiumStudio/Printiun-Consig/actions/runs/47533048469): 5/5 jobs, 60 JVM e 66 instrumentados em cada API26/36, 126 cenários/192 execuções, isolamento offline antes/depois, OSV união lock/metadata sem alertas retornados (cobertura não exaustiva), 38 caminhos de 39 autorizados, 11 commits. G08/G10 físicos e aceite operacional continuam pendentes. Referências internas: ROADMAP, ARCHITECTURE, ENGINEERING-STANDARD, QUALITY-GATE, PC-02 scope, Entities, Daos, CoreRepository. Reusar Merchant, Stand, Location, Visit, CountLine, StockMovement, StockBalance, AuditEvent, Settings. Room v2 e 14 tabelas mantidos: nenhuma migration, tabela, índice ou dependência nova. JSONs v1/v2, lockfile, metadata, Gradle, manifest, testes anteriores e workflows/verificadores anteriores intocados. Sem merge, hospedagem, serviço pago, instalação física, Google Play, Copilot, cloud ou mudanças em outros projetos.

## 2. Requisitos
R01 Comércio: cadastrar e editar nome (1–120), contato opcional (<=200), endereço opcional (<=200), dia semanal ISO 1–7, comissão 0..10000 bps (default 3000 = 30%, Printium 70%). Texto trim, sem controles, dados privados, sem geocodificação. Identidade por ID, aviso de possíveis duplicados sem bloquear nomes iguais. Busca parametrizada e paginação 50/máx100, ordem estável name/id; filtro ativo e dia. Detalhe com expositores e próxima visita.
R02 Expositor: código global único normalizado ROOT (1–64 ASCII A-Z0-9._- novos; preservar legado), merchant imutável, capacidade 1..1.000.000 peças para novos/edições, data ISO yyyy-MM-dd, ativo. Reusar createStand e Location(STAND) 1:1 transacional. Capacidade nunca abaixo do saldo agregado. Inativar stand apenas vazio e sem visita OPEN; inativar merchant apenas todos stands inativos, vazios e sem OPEN. Reativar merchant antes de stand; não reutilizar código ou apagar histórico. Detalhe SKU/quantidade, ocupação, vagas e histórico paginado. Legados fora dos limites permanecem legíveis sem truncar.
R03 Entrega central→stand, devolução stand→central, transferência stand→stand. Lote até 100 SKUs distintos, qty 1..1.000.000 por SKU, origens/destinos distintos. Stand destino e merchant ativos; produto ativo para destino stand; retorno inativo permitido. Proteger visita OPEN contra transferências externas (inclusive caminho unitário anterior; preserve testes existentes, avaliar regra de snapshot stale já prevista no CoreRepository; se conflito com contrato PC01, manter contrato legado e impedir somente novo fluxo, documentar risco e pedir aprovação antes de quebrar regressão). Não interferir com movimentos internos do acerto. Mostrar disponibilidade, capacidade total, confirmar revisão esperada de ambos locais; validar integralmente e aplicar atomicamente com perform/movement, checked arithmetic, sem saldo negativo. Referência comum, eventos distintos por linha, motivo obrigatório 1–200, timestamp efetivo, idempotência por UUID e digest canônico com ordenação por SKU ID. Retorno externo tipo RETURN, transferência TRANSFER; sem venda ou acerto implícito. Histórico por referenceId, paginação, detalhe, preservar movimentos legados.
R04 Agenda/visitas: semana e próximos 14 dias derivados localmente do dia configurado e Clock injetável America/New_York; sem alarme/notificação/GPS. Status OPEN/CLOSED/CANCELLED; openVisit existente com snapshot/período, uma OPEN por stand, bloquear sobreposição CLOSED. Cancelar somente OPEN sem acerto, motivo auditado, manter count_lines, sem alterar estoque. Refresh explícito com motivo; nenhuma contagem ou venda inventada. Comissão não alterável durante visita OPEN no merchant para novos fluxos e compatibilidade do método anterior verificada; snapshots fechados permanecem imutáveis. PC04 continua responsável por contagem, acerto, pagamento e comprovante.
R05 UI nativa Compose: entrada Comércio/Expositores/Agenda, listas, detalhe, formulários, entrega multi-SKU com prévia, confirmação e mensagens de erro, cancelar/retentar/revisão stale. Sem WebView, mapas, relatórios financeiros, rotas, ranking/rotação, PDF, backup, biometria. Quantidade e capacidade legíveis com fonte ampliada; labels sem depender apenas de cor.

## 3. Contratos e invariantes
UI UDF→ViewModel→CoreRepository único escritor→Room/Flow; MerchantReadRepository leitura paginada. DAO @Query parametrizada, escape LIKE %, _, barra invertida, sort whitelist, busca <=200. DTOs imutáveis. Edição CAS via snapshot esperado completo de Merchant/Stand comparado dentro da transação (sem novo campo schema); replay antes de CAS; diferença retorna conflito e exige refresh explícito. AuditEvent único por operação e digest length-prefixed dos dados, retry mesmo ID e payload retorna ref original, divergência rejeitada. Stock revision existente por count de movimentos nas duas localizações; transação valida ambos, todos produtos, saldo e capacidade agregada, movimento por linha e audit no mesmo commit; rollback integral em erro concorrente. Sem delete de merchants/stands/locations/movimentos/visitas. Não usar SQL dinâmico, float financeiro ou soma que possa transbordar. Comissão em bps; valores fechados existentes preservados. Não usar data de instalação para retroagir ledger. Visita cancelada permanece visível, não pode fechar/recontar. Erros tipados, sem PII em mensagens técnicas.
Propostas API: editMerchant(op,id,expected,patch), setMerchantActive(op,id,expected,active), editStand(op,id,expected,patch), setStandActive(op,id,expected,active), transferBatch(op,from,to,expectedFromRevision,expectedToRevision,lines,reason), cancelVisit(op,id,reason), read flows merchant/stand/stock/delivery/visit. Reusar createMerchant/createStand/openVisit/refreshVisit; preservar assinaturas e regressões PC01/02. Se restrição nova quebrar contrato anterior, parar e registrar evidência antes de alterar semântica. Saldo e ledger única fonte de verdade.

## 4. Allowlist exata — 31 caminhos (6 existentes + 25 novos)
Baseline futuro: commit deste escopo, descendente direto PC02. Branch feature/pc-03-merchant-stand-management somente após autorização exata. Não contar este Markdown nos arquivos de implementação.
### Modificar
- `app/src/main/java/com/printium/consign/data/Daos.kt`
- `app/src/main/java/com/printium/consign/data/CoreRepository.kt`
- `app/src/main/java/com/printium/consign/domain/OperationResult.kt`
- `app/src/main/java/com/printium/consign/ConsignApplication.kt`
- `app/src/main/java/com/printium/consign/MainActivity.kt`
- `app/src/main/res/values/strings.xml`
### Criar
- `app/src/main/java/com/printium/consign/domain/MerchantRules.kt`
- `app/src/main/java/com/printium/consign/domain/StandRules.kt`
- `app/src/main/java/com/printium/consign/domain/TransferRules.kt`
- `app/src/main/java/com/printium/consign/domain/OperationsModels.kt`
- `app/src/main/java/com/printium/consign/data/MerchantReadRepository.kt`
- `app/src/main/java/com/printium/consign/ui/OperationsState.kt`
- `app/src/main/java/com/printium/consign/ui/OperationsViewModel.kt`
- `app/src/main/java/com/printium/consign/ui/MerchantListScreen.kt`
- `app/src/main/java/com/printium/consign/ui/MerchantEditorScreen.kt`
- `app/src/main/java/com/printium/consign/ui/MerchantDetailScreen.kt`
- `app/src/main/java/com/printium/consign/ui/StandEditorScreen.kt`
- `app/src/main/java/com/printium/consign/ui/StandDetailScreen.kt`
- `app/src/main/java/com/printium/consign/ui/DeliveryScreen.kt`
- `app/src/main/java/com/printium/consign/ui/VisitScheduleScreen.kt`
- `app/src/test/java/com/printium/consign/domain/MerchantRulesTest.kt`
- `app/src/test/java/com/printium/consign/domain/StandRulesTest.kt`
- `app/src/test/java/com/printium/consign/domain/TransferRulesTest.kt`
- `app/src/androidTest/java/com/printium/consign/data/MerchantRepositoryTest.kt`
- `app/src/androidTest/java/com/printium/consign/data/StandRepositoryTest.kt`
- `app/src/androidTest/java/com/printium/consign/data/DeliveryRepositoryTest.kt`
- `app/src/androidTest/java/com/printium/consign/data/VisitLifecycleTest.kt`
- `app/src/androidTest/java/com/printium/consign/ui/OperationsUiTest.kt`
- `.github/workflows/pc-03-quality-gate.yml`
- `scripts/verify-pc03.py`
- `docs/PC-03-HOMOLOGATION.md`
 
## 5. Testes — 54 novos cenários (24 JVM, 30 instrumentados)
Cada ID corresponde a método distinto, sem skip/duplicação. Regressão integral PC01/02. Total 180 cenários distintos: 84 JVM, 96 instrumentados; 276 execuções (84 + 96*2).
| IDs | Classe | Oito/seis cenários obrigatórios |
|---|---|---|
| U01–08 | MerchantRulesTest | nome trim/limite; controles; contato/endereço limite; dia ISO; comissão default; limites bps; igualdade snapshot; busca wildcard |
| U09–16 | StandRulesTest | código normalizado; inválido; data ISO; capacidade positiva; limite; ocupação exata; overflow; inativação com saldo/visita |
| U17–24 | TransferRulesTest | origem/destino distintos; lote vazio/máx; SKU duplicado; qty inválida; aritmética overflow; capacidade total; payload ordenado determinístico; revisão stale |
| I01–06 | MerchantRepositoryTest | CRUD e busca; duplicidade legítima; CAS concorrente; comissão aberta protegida; inativação dependentes; replay/audit |
| I07–12 | StandRepositoryTest | código único; location 1:1; editar capacidade; rejeitar redução abaixo saldo; inativar vazio e reativar; proteção merchant/visita |
| I13–18 | DeliveryRepositoryTest | lote entrega atômico; saldo/capacidade e rollback; devolução inativo; transferência stand→stand; stale e replay; ledger referência/quantidade/reconciliação |
| I19–24 | VisitLifecycleTest | agenda com Clock e timezone; abertura snapshot; impedir duplicata/período fechado; cancelamento auditado sem movimento; refresh e status; regressão snapshots comissão/acerto e restart |
| I25–30 | OperationsUiTest | lista busca/filtro/empty; merchant editor validação; stand detalhe/capacidade; entrega prévia/confirmação; stale/error/retry; navegação/agenda/fonte ampliada |
Todos dados sintéticos. Testar legado com 14 tabelas e schema v2 idêntico; nenhuma alteração em testes anteriores. Verificar performance de listagem paginada com fixture sintética e registrar tamanho, dispositivo e latência sem fabricar meta validada.

## 6. Homologação 10 critérios
G01 build strict/lint/lock/checksums/schema v1/v2 iguais; G02 catálogo PC02 preservado; G03 saldo/capacidade/transferências e rollback; G04 merchant/stand/agenda/visita e audit; G05 USD/comissão em bps e snapshots; G06 regressão acertos/pagamentos; G07 idempotência/CAS/restart/consistência; G08 API26/36 offline antes/depois + físico pendente; G09 permissões/segredos/OSV union sem bypass; G10 UX, acessibilidade, aceite operador e físico. 5/5 jobs: validate, build-lint-unit, instrumented26, instrumented36, aggregate. 180/180 cenários e 276/276 execuções, zero skips/erros; 0 alertas reportados, escopo exato. Sem homologação integral 10/10 antes de evidência física/aceite.
CI reusa estratégia PC02: checkout SHA256 exato, read-only permissions, pins imutáveis já verificados, build único strict produz APK par, checksum e assinatura verificados em ambos emuladores descartáveis; runner direto com parser de IDs/status e prova offline PC01 antes/depois. Verificador PC03 separado; não editar predecessores; exigir regressão integral e preservar lock/metadata/JSONs contra base congelada; usar auditoria OSV union PC02. Nada de dados reais, permissões novas, serviços externos pagos. Nenhuma execução em aparelho do usuário.

## 7. Sequência e controle
A: domínio + consultas + operações merchant/stand. B: entrega atômica e visita/agenda. C: UI/UDF. D: 54 testes novos, CI isolado, homologação e evidência. Cada bloco: commit, diff allowlist, execução/testes, correção no escopo, documentação e checkpoint SentinelX. Se falhar preservar base PC02; revert commit isolado; sem migrations/downgrade. MIT contratos/invariantes (6.005), Harvard CS50 SQL transações/constraints, Yale UX Field Guide e modularidade, Engineering Excellence Standard v1.0 e regras de aprovação/publicação; referências educacionais, não certificação. Decisões propostas: 31 caminhos, 54 testes, schema v2 sem alterações, lote até 100 SKUs, CAS por snapshot/revisão, inativação sem perda, regras OPEN compatíveis com legado, comissão default 30%. Solicitar aprovação exata para implementação; nenhuma alteração funcional neste commit.
