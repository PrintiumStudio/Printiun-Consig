# Arquitetura Android — proposta PC-01

Um módulo Gradle app, Kotlin, Jetpack Compose, Material 3, ViewModel/UDF, coroutines/Flow, Room/SQLite como fonte de verdade. Separar pacotes ui, domain, data e infrastructure apenas conforme necessidade. Sem microserviços, backend ou autenticação remota. Fixar versões compatíveis de JDK, AGP, Kotlin, Compose e Room na aprovação de PC-01; minSdk definido a partir do Android real do proprietário. Dependências mínimas, sem bibliotecas pagas.

## Fluxo
UI envia eventos -> ViewModel mantém estado -> casos de uso validam invariantes -> repositório/DAO executa transação Room -> Flow atualiza UI. Escritas confirmadas persistem antes de sucesso visual. Operações repetidas têm ID idempotente. Nenhum dado crítico depende de memória ou rede.

## Telas
Início (vendas, recebidos, pendências, reposições, visitas); Comércios (stands, capacidade, entrega, contagem e histórico); Catálogo (foto, SKU, variantes, preço/custo, status); Acertos (contagem, divergência, revisão, pagamento e comprovante); Estoque (saldo central, transferências, produção e renovação). Relatórios e backup via configurações. Filtros, estados vazios, busca, erros recuperáveis e confirmação de ações financeiras. Português e comprovante bilíngue.

## Segurança
Arquivos privados do app; Photo Picker ou câmera com permissão mínima, sem upload; biometria/credencial do dispositivo via BiometricPrompt (opcional); Keystore para chaves, não presumir criptografia integral do SQLite. Não pedir INTERNET se não necessário. Exportação deliberada via Storage Access Framework; backup protegido por senha/criptografia autenticada se sair do sandbox, manifesto de versão e hashes, fotos incluídas. Validar formato, limites, integridade e compatibilidade antes da restauração atômica; manter backup anterior. Nenhum dado em CI. Não armazenar credenciais de meios de pagamento.

## Distribuição
GitHub Actions em runner Android/Linux: wrapper Gradle, build, lint, unitários, instrumentados em emulador; release assinado com chave protegida fora do Git e SHA-256 do APK. Mesmo applicationId e chave nas atualizações. Instalação direta via Android/Windows, sujeita às permissões e políticas do dispositivo. Não usar Google Play. Testar modo avião, reinício/process death, atualização e restauração em aparelho real. CI e APK ainda não existem.
