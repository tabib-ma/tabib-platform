# Déploiement sur une VM Azure

Une VM Ubuntu (4 vCPU, 16 Go) exécute la pile avec Docker Compose. Caddy est la seule entrée publique
(80 et 443). Le job `deploy` de `cd.yml` se connecte à Azure par OIDC et lance
`infrastructure/deploy/deploy.sh` par `az vm run-command` : ni SSH, ni mot de passe dans GitHub.

## Limites à connaître : profil `dev`

`config-repo/application-prod.yml` ne suffit pas pour démarrer : Kafka y est en `SASL_SSL`, sans adresse ni
identifiants. La VM garde donc le profil `dev`, réservé à une **démo avec des données fictives** :

- **MFA coupée** (`mfa-required: false`), y compris pour les administrateurs ;
- **emails** : gardés dans Mailpit tant que `SMTP_HOST` est vide dans `.env` (§2, « Vrais emails ») ;
- journaux applicatifs en `DEBUG`, Kafka sans chiffrement ni compte sur le réseau interne ;
- Kafka n'a pas de volume : recréer son conteneur perd les événements non traités.

## 1. Créer la VM

Sous Git Bash, après `az login`. Choisir les valeurs ; `DNS_LABEL` doit être unique dans la région.

```bash
export MSYS_NO_PATHCONV=1
RG=<groupe> LOCATION=<région> VM=<nom-vm> DNS_LABEL=<nom-dns> ADMIN=<utilisateur> MY_IP=<votre-ip-publique>
az group create -n "$RG" -l "$LOCATION"
az vm create -g "$RG" -n "$VM" --image Ubuntu2404 --size Standard_B4ms --os-disk-size-gb 64 \
  --admin-username "$ADMIN" --generate-ssh-keys --public-ip-sku Standard \
  --public-ip-address-dns-name "$DNS_LABEL" --nsg "$VM-nsg" --nsg-rule NONE
az network nsg rule create -g "$RG" --nsg-name "$VM-nsg" -n web --priority 100 \
  --access Allow --protocol Tcp --destination-port-ranges 80 443
# SSH : votre adresse seulement, le temps de l'installation
az network nsg rule create -g "$RG" --nsg-name "$VM-nsg" -n ssh-temp --priority 110 \
  --access Allow --protocol Tcp --destination-port-ranges 22 --source-address-prefixes "$MY_IP"
az vm show -d -g "$RG" -n "$VM" --query fqdns -o tsv   # valeur de PUBLIC_HOST
```

Avec un autre domaine, créer un enregistrement DNS vers la VM **avant** le premier déploiement.

## 2. Préparer la VM

En SSH : installer Docker Engine et le plugin Compose (2.24.4 ou plus) avec le dépôt `apt` officiel de Docker,
puis :

```bash
sudo git clone <url-https-du-dépôt> /opt/tabib
sudo install -m 600 /opt/tabib/.env.example /opt/tabib/.env
sudo nano /opt/tabib/.env
```

| Variable | Valeur |
| --- | --- |
| `PUBLIC_HOST` | Domaine public, sans `https://` |
| `TABIB_REGISTRY` | Registre et organisation, en minuscules (`REGISTRY` de `cd.yml`, puis le propriétaire du dépôt) |
| `TABIB_TAG` | Laisser vide : `deploy.sh` le remplit |
| `POSTGRES_PASSWORD`, `CONFIG_PASSWORD`, `VALKEY_PASSWORD` | `openssl rand -hex 24`, une valeur différente chacun |
| `TABIB_SECURITY_PHONEKEY`, `TABIB_APPOINTMENT_REASONKEY` | `openssl rand -base64 32`, une valeur différente chacun |
| `TABIB_DOCTORSERVICE_BASEURL` | `http://doctor-service:8080` |
| `TABIB_AI_API_KEY` | Facultative : vide, l'assistant est indisponible |

Les deux clés de chiffrement et `POSTGRES_PASSWORD` ne changent plus après le premier déploiement : les données
deviendraient illisibles. Ne jamais passer `.env` par `az vm run-command`, qui garde ses paramètres.

**Vrais emails.** Remplir `SMTP_HOST`, `SMTP_PORT` (587), `SMTP_USERNAME`, `SMTP_PASSWORD` et `SMTP_FROM`, puis
redéployer. TLS est exigé. Avec Gmail : `smtp.gmail.com`, l'adresse du compte pour l'utilisateur et l'expéditeur, et
un **mot de passe d'application** (jamais celui du compte). Les comptes de démo en `@tabib.example` n'existent pas :
leurs emails seront refusés par le fournisseur.

Les images GHCR sont privées à leur création. Les rendre publiques (page de chaque package), ou exécuter sur la
VM `sudo docker login <registre> -u <compte>` avec un jeton limité à `read:packages`.

Fermer ensuite SSH : `az network nsg rule delete -g "$RG" --nsg-name "$VM-nsg" -n ssh-temp`.

## 3. Relier GitHub à Azure (OIDC)

L'identité ne peut que lire cette VM et y lancer une commande.

```bash
REPO=<organisation>/<dépôt>
SUB=$(az account show --query id -o tsv)
VM_ID=$(az vm show -g "$RG" -n "$VM" --query id -o tsv)
az identity create -g "$RG" -n "$VM-cd"
az identity federated-credential create -g "$RG" --identity-name "$VM-cd" -n github-production \
  --issuer https://token.actions.githubusercontent.com --audiences api://AzureADTokenExchange \
  --subject "repo:$REPO:environment:production"
az role definition create --role-definition "{\"Name\": \"$VM-deploy\", \"Description\": \"Deploiement\",
  \"Actions\": [\"Microsoft.Compute/virtualMachines/read\", \"Microsoft.Compute/virtualMachines/runCommand/action\"],
  \"AssignableScopes\": [\"/subscriptions/$SUB/resourceGroups/$RG\"]}"
az role assignment create --role "$VM-deploy" --scope "$VM_ID" --assignee-principal-type ServicePrincipal \
  --assignee-object-id "$(az identity show -g "$RG" -n "$VM-cd" --query principalId -o tsv)"
az identity show -g "$RG" -n "$VM-cd" --query "{client:clientId, tenant:tenantId}"
```

Si la connexion échoue avec `AADSTS700213`, recopier dans `--subject` le sujet exact affiché par l'erreur.

Dans GitHub, *Settings > Environments*, créer `production` **avant** la première fusion sur `main` (sinon GitHub
le crée sans approbation) : *Required reviewers*, et *Deployment branches* limité à `main`. Y ajouter :

- secrets : `AZURE_CLIENT_ID`, `AZURE_TENANT_ID`, `AZURE_SUBSCRIPTION_ID` ;
- variables : `AZURE_RESOURCE_GROUP`, `AZURE_VM_NAME`.

## 4. Déployer

Fusionner sur `main` (ou lancer `cd` à la main sur `main`), attendre les images, puis approuver le job `deploy`.
`deploy.sh` récupère les images, démarre, attend que tout soit sain et teste le site en HTTPS. Le job échoue si
la ligne `TABIB_DEPLOY_OK` manque.

Pour les données de démo (`DEMO_*_PASSWORD` remplis dans `.env`), rouvrir SSH pour votre adresse. La passerelle
n'est pas publiée : un relais temporaire l'ouvre sur `127.0.0.1` de la VM seulement.

```bash
sudo docker run --rm -d --name tabib-relais --network tabib_backend -p 127.0.0.1:8080:8080 \
  caddy:2.11.2-alpine caddy reverse-proxy --from :8080 --to api-gateway:8080
cd /opt/tabib && sudo bash infrastructure/demo/demo-data.sh
sudo docker stop tabib-relais
```

Pour lire Mailpit, même relais avec `--to mailpit:8025`, puis `ssh -L 8025:127.0.0.1:8080 <utilisateur>@<hôte>`.

## 5. Revenir en arrière

En cas d'échec, `deploy.sh` remet seul la dernière version réussie, et le job reste en erreur. Pour choisir une
version déjà publiée, sur la VM :

```bash
cd /opt/tabib && sudo bash infrastructure/deploy/deploy.sh <sha-complet>
```

Les migrations Flyway ne sont pas annulées : une migration doit rester compatible avec la version précédente.
Aucun volume n'est supprimé. Si le disque se remplit : `sudo docker image prune -a` (images inutilisées seulement).

## 6. Tout supprimer après la démo

Avec les variables des étapes 1 et 3 (`RG`, `VM`, `SUB`, `VM_ID`). **Irréversible** : la VM, son disque et toutes les données disparaissent. Vérifier d'abord la liste.

```bash
az resource list -g "$RG" -o table
az role assignment delete --role "$VM-deploy" --scope "$VM_ID"
az role definition delete --name "$VM-deploy" --scope "/subscriptions/$SUB/resourceGroups/$RG"
az group delete -n "$RG"
az group exists -n "$RG"   # doit afficher false
```

Supprimer aussi l'environnement `production` de GitHub, le jeton `read:packages` et l'enregistrement DNS éventuels.
