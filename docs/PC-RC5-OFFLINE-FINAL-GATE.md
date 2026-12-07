# CONSIGNIUM RC.5 — Offline Final Gate

**Data:** 2026-12-07 | **Estado:** documentação final de evidências; liberação comercial BLOQUEADA até fechamento das pendências.  
**Escopo autorizado:** exclusivamente este documento, em branch isolada. Não constitui aprovação independente nem autorização de release.

## 1. Baseline imutável e identificação

- Commit homologado: `b4116e917a61b1e78e0fb47750429fe4adb6166ddc1ae869700e640ab4ea1497`.
- Android nativo, offline, um operador, USD; package `com.printium.consign`; versionName `1.0.0-rc.5`; versionCode 6; minSdk 26, targetSdk 36.
- Room v3, 14 tabelas; SHA-256 do schema: `187e55aeaf0b90e2db3485fabcec906167c9e8eb2ba20468fde24117224d0080`.
- SHA-256 do APK unsigned registrado pelo CI: `5bf08a64937303e529c055d64f1637945604fb1a74393ff73082e8da7727ffd4`.
- SHA-256 do APK assinado e do base.apk extraído do S26, idênticos nas saídas PowerShell fornecidas pelo proprietário: `3d9324f0990ad4a8ad59d06c3ac3b055f8f34d3280f01898258613b2a3a44b4d`.
- Certificado permanente SHA-256: `0534a99ea291c66cb3e7994f58e2048c167ba7f23f4e03551428c79e1e9f89e1`; um assinante RSA 3072, v2/v3 válidas, apksigner exit 0. Os avisos Java não invalidaram a verificação. Evidência fornecida pelo proprietário, não inspeção independente dos bytes pelo auditor. A vinculação do unsigned ao signed por recibo do script local permanece a confirmar documentalmente.
- Nenhuma chave privada, backup, imagem de cliente, dado comercial ou segredo é incluído neste documento.

## 2. Evidência CI congelada

[Run 47676103915](https://github.com/PrintiumStudio/Printiun-Consig/actions/runs/47676103915), 2026-12-06, cinco jobs concluídos com sucesso:

| Job | ID | Resultado |
|---|---:|---|
| validate | 146166176281 | SUCCESS |
| build-lint-unit | 146166176602 | SUCCESS |
| instrumented (36) | 146169189489 | SUCCESS |
| instrumented (26) | 146169189536 | SUCCESS |
| aggregate | 146173451662 | SUCCESS |

228 JVM + 338 API26 + 338 API36 + 37 contratos = **941 execuções aprovadas**, sem duplicar contagens. Agregador confirmou 941, explicitando assinatura permanente e aceite físico separados. Quatro verificações adicionais de atualização RC.3/RC.4 → RC.5 com chaves descartáveis e digests coincidentes, em ambos os emuladores, não representam teste de qualquer migração futura.

O [validate](https://github.com/PrintiumStudio/Printiun-Consig/actions/runs/47676103915/job/146166176281) registrou em 2026-12-06 16:57:02 UTC: `OSV Maven check: no advisories returned; ecosystem coverage is not exhaustive`. O verificador strict chama `pc02.supply_chain(True)`. Compilação/lint com verificação estrita das dependências, lock e checksums preservados. Evidência histórica do commit; não nova consulta nem garantia de ausência de vulnerabilidades.

Os logs [API26](https://github.com/PrintiumStudio/Printiun-Consig/actions/runs/47676103915/job/146169189536) e [API36](https://github.com/PrintiumStudio/Printiun-Consig/actions/runs/47676103915/job/146169189489) registram 338 casos distintos aprovados em cada API, modo avião, Wi-Fi desabilitado, ausência de rede default e rotas públicas antes/depois. Os cenários PC06I31–I50 e PC07I17–I24 (28 por API, 56 execuções) estão incluídos nos 941, não são novos testes. Cobrem integridade/roundtrip, substituição, replay, ledger, fotos, rollback, reinício, bloqueio de escrita, origem/segurança, aliases, Unicode, falta de espaço e metadados.

| Benchmark sintético de 75 fotos (~100 MiB) | API26 | API36 |
|---|---:|---:|
| Exportação | 12,21 s | 7,29 s |
| Verificação | 7,39 s | 4,11 s |
| Restauração | 11,05 s | 6,36 s |

São medições em emuladores, não medições físicas do S26. Nenhum novo workflow ou execução foi solicitado nesta documentação.

## 3. Aceite físico e backup inicial

O proprietário declarou que ainda não inseriu dados comerciais. A imagem fornecida da tela Revisão da restauração, backup de 2026-12-07 às 07:57:02 EST, mostra as 14 contagens atual/entrada: locations 1→1, settings 1→1, outras 12 tabelas 0→0. Evidência de leitura, autenticação e validação prévia de backup vazio; não comprova restauração concluída de dados preenchidos. A imagem não é publicada no repositório.

Aceite do proprietário: 10/10 itens gerais e 7/7 itens de recuperação declarados (duas cópias verificadas, ambiente separado, estoque, financeiro, fotos, reinício offline). Preservar as declarações sem equipará-las a comprovantes técnicos. Não há relatório detalhado do ambiente separado nem comparação dos registros recuperados fornecidos. Os testes sintéticos do CI constituem evidência distinta. Não restaurar sobre o S26 principal, inserir dados reais, desinstalar, limpar ou fazer downgrade.

## 4. Auditoria técnica e limites

Revisão de componentes críticos do código no baseline (não revisão exaustiva de cada linha, nem certificação independente): AES-256-GCM, tags 128 bits, salt aleatório de 16 bytes, nonce 12 bytes, PBKDF2-HMAC-SHA256 600.000 iterações, frames/cabeçalho/final autenticados, SHA-256, limites de arquivo e registros; staging privado e banco temporário, validação canônica, integridade SQLite e chaves estrangeiras, reconciliação de estoque/financeiro e fotos, transação Room e journal de recuperação, bloqueio de escrita em estado incerto. A restauração substitui integralmente, não mescla. Origem e backup de segurança separados, hashes reconferidos. Sem permissão INTERNET no APK offline, cleartext desabilitado, backup automático Android desabilitado e proteção de captura nas telas sensíveis de backup. O SQLite operacional e fotos não têm criptografia adicional própria do app; dependem do isolamento e proteção Android. Dados temporários/limpeza de buffers best effort. PDFs/CSVs exportados não são criptografados automaticamente; o escritor de comprovante de acerto não confere novamente o hash da cópia externa como os relatórios. Manter arquivos e aparelho protegidos.

## 5. Matriz de fechamento

| Gate | Situação e evidência restante |
|---|---|
| CI e dependências | PASS histórico: 941, 5 jobs, OSV Maven sem alertas retornados; cobertura limitada. Reavaliar se houver alterações ou nova informação relevante. |
| Identidade/assinatura | PASS com evidência do proprietário: hashes local/instalado coincidentes e certificado esperado; confirmar recibo de linhagem do script de assinatura quando disponível. |
| Backup inicial | Validação pré-restauração vazia corroborada por imagem; não repetir restauração no aparelho principal. |
| Recuperação preenchida | PASS sintético CI; aceite 7/7 declarado. Registrar ambiente separado, recibos/digests sanitizados, comparação de contagens/fotos/estoque/financeiro, reinício e duas cópias efetivamente verificadas. Pendente evidência física detalhada. |
| Proteção operacional | Confirmar bloqueio seguro, patches do aparelho, acesso individual, custódia da chave e cópias protegidas; sem divulgar senhas ou arquivos. |
| SAF/desempenho | Evidência/disposição dos testes físicos de criação, identidade, reabertura, falha de provedor, alias, espaço, pico de disco e KDF separado; não inferir do benchmark emulado. |
| Relatórios/UX | Evidência ou disposição explícita do comprovante exportado sem reread/hash, formato PDF por linhas, progresso por etapas, contagem humana de 50 unidades, fonte 200% e TalkBack. |
| Recuperação assistida | Procedimento destrutivo assistido permanece fora do escopo; bloqueio preserva dados em estado incerto. Documentar limitação; nenhuma alteração destrutiva. |
| Revisão independente | PENDENTE: segundo revisor qualificado sem participação na implementação, avaliação e relatório com achados, evidências e disposição. |
| Release | BLOQUEADO: fechar pendências obrigatórias, registrar decisão explícita do proprietário após avaliação. Não declarar 10/10 global. |

O proprietário não precisa cadastrar produtos reais para fechar a homologação. Qualquer teste complementar usa dados sintéticos e ambiente separado, requer escopo exato e autorização específica; não repetir a suite já aprovada sem necessidade.

## 6. Formulário de revisão independente — não preenchido

Revisor / qualificação / independência: ____________________

Data, commit, APK e escopo: ____________________

Método, evidências e limitações: ____________________

Avaliar os grupos de controles OWASP MASVS (referência técnica, não certificação): armazenamento, criptografia, autenticação/acesso, plataforma, qualidade do código/dependências, resiliência e privacidade. Justificar não aplicabilidade de controles de rede ao binário offline; reavaliar na futura versão conectada. Conferir criptografia e ciclo de vida das chaves, limpeza e proteção temporária, recuperação transacional, limites e provedores de armazenamento, exportações, assinatura e compatibilidade de atualização. Registrar cada achado, evidência, impacto, responsável, correção ou disposição fundamentada.

Conclusão: [ ] aprovado [ ] condicionado [ ] reprovado

Pendências / justificativa / assinatura / data: ____________________

Esta documentação consolida a auditoria técnica já efetuada e **não** declara revisão independente realizada.

## 7. Continuidade, escopo e governança

Preservar package, certificado permanente, versionCode crescente, Room/dados/histórico; validar migrações e leitura/migração de PCBACK01 antes de futuras atualizações. Verificar backup restaurável antes de atualizar; preferir correção forward, sem downgrade destrutivo. PC-09/servidor e cloud não são pré-requisitos técnicos do candidato offline e continuam sujeitos a gates e aprovações próprias.

Único caminho autorizado: `docs/PC-RC5-OFFLINE-FINAL-GATE.md`, branch `docs/pc-rc5-offline-final-gate` criada a partir do baseline. Nenhum código, dependência, teste, manifesto, workflow, chave ou dado alterado; nenhum merge, instalação, VPS, deployment ou publicação de APK. Sincronização documental SentinelX `sxc_E8S0XYR9`. A decisão de release não é abrangida por esta autorização.

## Fontes

- [Baseline RC.5](https://github.com/PrintiumStudio/Printiun-Consig/tree/b4116e917a61b1e78e0fb47750429fe4adb6166ddc1ae869700e640ab4ea1497)
- [Evidência CI final](https://github.com/PrintiumStudio/Printiun-Consig/blob/90f3e21dfc256c078cf671a7e82a6c414a21054a2e26d2bb5c8c745cdb8231f1/docs/PC-08-5A-FINAL-CI-EVIDENCE.md)
- [Aceite físico PC-07](../docs/PC-07-DEVICE-ACCEPTANCE.md), [revisão PC-07](../docs/PC-07-SECURITY-PERFORMANCE-REVIEW.md), [Quality Gate](../docs/QUALITY-GATE.md).
- SentinelX sxc_E8S0XYR9, revisões 1–11, e evidências sanitizadas do proprietário; pacote local Final Security & Recovery Evidence Pack.
