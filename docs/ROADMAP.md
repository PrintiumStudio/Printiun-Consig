# Roadmap — Android exclusivo

PC-P0: documentação somente, revisão do proprietário.
| Etapa | Entrega proposta | Critério de saída |
|---|---|---|
| PC-01 | Projeto Gradle Android, entidades, DAOs, migrações, regras de domínio, fixtures e CI inicial | build/lint/unitários; persistência e invariantes |
| PC-02 | Catálogo, fotos, variantes, preço/custo, estoque central | CRUD validado; histórico; fotos locais |
| PC-03 | Comércio, stand, entrega, transferência e visitas | balanço reconciliado e transferências atômicas |
| PC-04 | Contagem, venda, acerto, comissão, pagamento e comprovante | USD preciso, divergências, parcial, reversão |
| PC-05 | Reposição, rotação, ranking de giro e produção | estoque disponível, capacidade e histórico |
| PC-06 | Dashboard, relatórios, CSV e backup/restauração | reconciliação, proteção e recuperação completa |
| PC-07 | Regressão, acessibilidade, testes físicos, APK e atualização | 10/10 com evidências, aprovação separada de instalação |

Cada etapa começa com escopo exato de arquivos, versões, riscos, testes e rollback. Nenhuma etapa de código aprovada em PC-P0. Registrar commit, resultado real e pendências; não avançar se gate falhar. MVP: operador único, sem portal, pagamentos integrados, cloud, servidor, iOS ou publicação em loja. Validar modelo/versão Android antes de fixar minSdk. Meta proposta de usabilidade: acerto típico de 50 peças em até 5 minutos, a medir com operador real.
