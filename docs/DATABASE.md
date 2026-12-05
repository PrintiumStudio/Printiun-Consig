# Modelo lógico Room/SQLite — proposta

IDs UUID, timestamps UTC e data local de negócio (fuso configurável); valores monetários em Long centavos USD, percentuais em basis points (3000 = 30%). Quantidades inteiras não negativas, FKs, índices e unicidade conforme domínio. Não usar float/double para dinheiro.

| Entidade | Campos principais |
|---|---|
| Product | id, sku único, nome, categoria, variante, photoId, priceCents, costCents opcional, ativo |
| Photo | id, relativePath, mime, hash |
| Merchant | id, nome, contato, endereço, commissionBps, visitDay, ativo |
| Stand | id, merchantId, code único, capacity, installedDate, ativo |
| Location | id, tipo CENTRAL/STAND, standId opcional |
| StockMovement | id, eventId, productId, fromLocationId, toLocationId, qty, tipo, occurredAt, referenceId, motivo |
| StockBalance | locationId, productId, qty, unique pair; projeção reconciliável do ledger |
| Visit | id, standId, periodStart/End, status, createdAt |
| CountLine | visitId, productId, expectedQty, countedQty, soldQty, lostQty, damagedQty, returnedQty, unresolvedQty |
| Settlement | id, visitId único, period, commissionBps snapshot, grossCents, adjustmentCents, taxCents, commissionCents, printiumDueCents, status, confirmedAt |
| SaleLine | settlementId, productId, sku/nome snapshot, qty, priceCents, costCents nullable, discountCents, netCents |
| Payment | id, settlementId, amountCents, method, paidAt, reference, reversalOf opcional |
| AuditEvent | id, operationId, entity, action, timestamp, reason |
| Settings | schemaVersion, locale, timezone, defaultCommissionBps, backup preferences |

Tabela final e migrações exigem aprovação PC-01. Movimentos de entrega, retirada, transferência, venda confirmada, perda/avaria e correção são eventos distintos. Uma transferência cria efeitos de origem/destino atômicos. Saldo esperado = inicial + entradas - saídas confirmadas. Diferença física exige classificação; não fechar com divergência pendente. Evitar contar reposição como venda. Não permitir estoque negativo ou quantidade fracionária. Confirmar acerto e vendas na mesma transação; impedir dupla confirmação com constraints e idempotência; reverter por evento vinculado, não sobrescrever história. Pagamentos não alteram quantidade vendida. Em caso de cancelamento, recompor saldo por lançamento compensatório explícito.

## Financeiro
Base de comissão proposta = receita líquida de mercadorias após descontos/devoluções aprovados, sem sales tax. Validar responsabilidade tributária, taxas e perdas antes de operação. Calcular comissão por acerto arredondando ao centavo HALF_UP com aritmética inteira de overflow verificado; parte Printium = base - comissão. Exemplo $100.00 -> $30.00 + $70.00; $0.05 x 30% = $0.02 comissão, $0.03 Printium. Para estorno usar valores originais proporcionais e garantir que estornos totais reproduzam centavos originais. Não confundir receita com pagamento, nem contribuição com lucro líquido. Recebido = soma líquida dos pagamentos; saldo = devido - recebido; excesso explícito, não ocultar. Custo desconhecido não equivale a zero. Snapshot de preço/custo/comissão em cada acerto; alterações futuras não reprecificam históricos. Descontos e estornos exigem referência e justificativa.

## Testes
Transação interrompida, concorrência, replay, duplicatas, capacidade, arredondamento/overflow, preço/comissão alterados, pagamento parcial/excesso, divergência, migração de schema e restauração. Não usar destructive migration.
