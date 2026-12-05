# PC-01 — Registro de implementação e homologação

Autorização do proprietário: 42 caminhos da revisão 8; repositório público, branch isolada, sem serviços pagos, merge ou instalação física. Base: ce4da2856b0a49d82cd1e23b4e39808b1a31f8f8d6654ffb366a76834c52f3d9.

## Estado inicial da implementação
Fonte Android, 14 entidades Room, DAOs, domínio, operações internas transacionais, UI mínima e 66 cenários escritos (36 JVM, 30 instrumentados). Nenhum resultado de execução ainda confirmado neste relatório. Versões candidatas do escopo e dependências diretas fixadas em catálogo; Gradle wrapper obtido do tag oficial v8.13.0, distribuição e JAR têm checksums oficiais no script/propriedades. CI usa checkout/upload-artifact/emulator-runner com commits de tags verificados.

Três arquivos devem ser gerados pela compilação real: app/gradle.lockfile, gradle/verification-metadata.xml, app/schemas/com.printium.consign.data.ConsignDatabase/1.json. Não foram simulados. Primeira execução de bootstrap coleta candidatos e executa testes; validate/aggregate permanecem falhos enquanto os três arquivos não forem commitados e revisados. Checksums gerados não constituem revisão independente de confiança; comparar fontes e revisar componentes. OSV Maven é verificação de cobertura parcial, não prova de ausência de vulnerabilidades. Revisar compatibilidade efetiva, permissões e diffs.

## Evidências pendentes
G01–G10 todos aguardam resultados reais. Não confundir 66 testes escritos com testes executados. Dispositivo real, acessibilidade prática, versão do aparelho, assinatura release, operação comercial, backup exportável e políticas fiscais permanecem fora da implementação inicial ou pendentes, conforme escopo. PC-07 permanece separado. Sem dados reais, nenhuma instalação física.

## Recuperação
Preservar branch main e docs. Corrigir apenas os caminhos autorizados; revert revisado se regressão. Não apagar banco de usuário. Registrar commit exato, CI run, casos e logs antes de qualquer homologação.

## Diagnóstico inicial e correções
Run 47466393470 (e6bec2e...) falhou antes do Gradle: os quatro jobs de checkout registraram "fatal: mismatched algorithms: client sha1; server sha256"; aggregate falhou corretamente. Correção: checkout Git nativo SHA-256 em repositório público, HEAD exato verificado, sem token persistido; histórico completo para comparar allowlist. Ações restantes mantidas por SHA. Não reduzir checks. Correção de compatibilidade API 26 (não usar BigInteger.longValueExact de API 31), recontagem auditada após mudança de estoque, teste de reconciliação de ledger e semântica de headings. Resultados do novo commit ainda pendentes.

Run 47466556670: checkout SHA-256 e verificação de escopo/wrapper bem-sucedidos; build e instrumentados falharam antes do Gradle por sdkmanager ausente (127); validate falhou corretamente pelos três arquivos gerados pendentes. SHA-256 do JAR conferido independentemente contra publicação Gradle: 81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f. Correção usa caminho SDK explícito ou instala ferramentas oficiais Linux 15859902 no runner descartável, checksum publicado 4e4c464f145a7512b57d088ac6c278c03c9eea610886b35a5e0804e74eedf583 (https://developer.android.com/studio/), sem VPS ou serviço pago. Não alterar SDK alvo ou gates.
