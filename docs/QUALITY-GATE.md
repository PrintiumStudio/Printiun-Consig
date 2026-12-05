# Quality Gate — 10 critérios obrigatórios

Estado inicial: todos PENDENTES. Nenhum CI, APK ou teste executado.

| # | Critério | Evidência exigida |
|---|---|---|
| 1 | Build | Gradle wrapper/JDK fixados; assemble, lint, unitários e instrumentados aprovados no commit exato |
| 2 | Catálogo | SKU único, fotos persistentes, variantes, edição e inativação preservam histórico |
| 3 | Estoque | Inteiros, sem negativos, transferências atômicas, conservação e reconciliação |
| 4 | Consignação | Entregas datadas, contagem semanal, perdas/avarias/devoluções separadas, divergência não vira venda |
| 5 | Financeiro | $100 -> $70/$30; arredondamento, descontos, tax separado, overflow e alterações de preço/comissão |
| 6 | Acerto e pagamentos | Parcial, saldo, excesso, estorno, snapshot, comprovante PT/EN coerente |
| 7 | Integridade | Replay, dupla confirmação, concorrência, falha no meio da transação e migração sem perda |
| 8 | Offline | Modo avião, fechamento do processo e reinício; todas operações essenciais locais |
| 9 | Segurança e recuperação | Permissões mínimas, sem segredos, backup protegido, restauração verificada com fotos e falha segura |
| 10 | UX e instalação | TalkBack, fonte ampliada, fluxo medido com operador, dispositivo físico, APK assinado e atualização sem perda |

## CI proposto
Jobs: build/lint; unitários; testes Room/migração e Compose instrumentados em emulador; revisão de dependências/segredos; artefato de teste com hash; agregador falha se critério automatizado falhar ou for indevidamente ignorado. Testes físicos e recuperação real ficam em checklist manual com evidência. Não confundir CI verde com homologação total. Sem workflow criado nesta etapa; definir versões e escopo em PC-01.

## Release
APK assinado somente após aprovação; chave fora do Git; SHA-256, versão e commit documentados. Backup exportado e restauração ensaiada antes de atualizar; evitar desinstalar ou apagar dados. Reversão de código via revert revisado e atualização compatível; se banco mudou, recuperação testada, nunca downgrade destrutivo. Registrar evidências, resultados, falhas e pendências. Não declarar 10/10 se qualquer critério estiver pendente.
