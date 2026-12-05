# PRINTIUM — Regras permanentes v1.0

1. Read-only por padrão. Implementação exige escopo exato (arquivos, dependências, riscos, testes, rollback) e aprovação do proprietário. Documentação explícita não autoriza código, publicação de APK, mudanças de acesso, serviços pagos ou merge.
2. Trabalhar em branch isolada; commits pequenos, rastreáveis; registrar checklist do que foi alterado e evidência real. Não avançar com falha não resolvida. Não inventar resultados, contagens ou homologação.
3. Preservar dados e histórico. Correções de movimentações confirmadas usam lançamentos compensatórios. Migrações testadas e backup restaurável antes de mudanças de esquema. Nunca usar fallback destrutivo em produção.
4. Manter Android nativo local, um operador, USD, sem servidor, sem cloud obrigatória, sem Google Play e sem integrações não autorizadas. Não interferir em outros repositórios.
5. Não incluir informações comerciais reais, fotos de clientes, backups, tokens, senhas, chaves ou keystore no Git, logs ou CI. Repositório público: somente material autorizado e sanitizado. Dados de teste fictícios. Não alterar visibilidade sem autorização.
6. Qualidade conforme docs/ENGINEERING-STANDARD.md e docs/QUALITY-GATE.md. Testar offline e dispositivo físico antes de homologação. Não enfraquecer testes para passar CI.
7. Release exige APK assinado com chave protegida, hash, testes de atualização preservando dados e instruções de recuperação; instalar somente após aprovação. Rollback de código por revert revisado; evitar downgrade de banco destrutivo, usar correção forward ou restauração validada.
