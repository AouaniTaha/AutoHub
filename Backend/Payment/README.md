# Instances du microservice Payment

Les deux instances portent le même nom Eureka (`PAYMENT`). Depuis PowerShell, lancez-les ensemble avec `./start-payment.ps1` dans ce dossier. Le script ouvre un terminal par instance : la première écoute sur `8087`, la seconde sur `8088`.

Pour les lancer manuellement, depuis `Backend/Payment` :

1. Démarrez Eureka sur `100.114.157.76:8761`, puis éventuellement le second Eureka sur son port configuré (par exemple `100.114.157.76:8762`).
2. Première instance : `mvnw.cmd spring-boot:run` (port `8087`).
3. Deuxième instance dans un autre terminal : `mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=instance-2"` (port `8088`).
4. Pour inscrire les deux instances sur les deux Eureka, définissez `EUREKA_SERVERS` avant leur démarrage avec les deux URL séparées par une virgule, par exemple `http://100.114.157.76:8761/eureka,http://<IP_EUREKA_2>:8762/eureka`. Si un seul Eureka est actif, les deux instances utilisent `http://100.114.157.76:8761/eureka` par défaut.

Les instances partagent la base H2 `./data/autohub_payment`. Enregistrez un moyen de paiement par `POST /api/payment-methods`, puis un paiement par `POST /api/payments` avec son `paymentMethodId`.
