# Commandes du projet. Tapez `make` pour la liste.
# Windows : utilisez Git Bash ou WSL.

SHELL := /usr/bin/env bash
MVN   := ./mvnw -B -ntp
FRONT := frontend
# Compose ne lit pas seul le .env de la racine : le fichier est dans infrastructure/.
COMPOSE := docker compose --env-file .env -f infrastructure/docker-compose.yml
REPO  ?=
PROFILE ?= core

.DEFAULT_GOAL := help
.PHONY: help prereqs setup fmt lint test it qa qa-fast secrets security branch contracts \
        jars up up-all down logs ps demo-data clean protect-main

help: ## Affiche cette aide
	@grep -hE '^[a-zA-Z_-]+:.*## ' $(MAKEFILE_LIST) | awk 'BEGIN{FS=":.*## "}{printf "  \033[36m%-14s\033[0m %s\n",$$1,$$2}'

## --- Poste ---------------------------------------------------------------
prereqs: ## Vérifie les outils installés (Java 25, Node 22, Docker, gitleaks…)
	@bash scripts/check-prereqs.sh

setup: prereqs ## Installe commitlint et lefthook, active les hooks Git
	npm install
	npx lefthook install
	cd $(FRONT) && npm ci

## --- Qualité locale (mêmes contrôles que la CI) -----------------------------
fmt: ## Formate le code Java (Spotless) et le front (Prettier)
	$(MVN) spotless:apply
	cd $(FRONT) && npx prettier --write src

lint: ## Formatage, nommage Java (Checkstyle), lint et types du front
	$(MVN) spotless:check checkstyle:check
	cd $(FRONT) && npm run lint -- --max-warnings=0 && npm run typecheck

test: ## Tests unitaires + ArchUnit + tests du front
	$(MVN) test
	cd $(FRONT) && npm run test -- --run

it: ## Tests d'intégration (Testcontainers) + couverture JaCoCo
	$(MVN) verify

secrets: ## Cherche des secrets dans tout l'historique de la branche (gitleaks)
	gitleaks git --log-opts="HEAD" --redact --verbose --exit-code 1 .

security: ## Dépendances vulnérables et mauvaise config (Trivy), analyse de code (Semgrep)
	docker run --rm -v "$$PWD:/src" aquasec/trivy:latest fs /src --scanners vuln --severity HIGH,CRITICAL --ignore-unfixed --exit-code 1
	docker run --rm -v "$$PWD:/src" aquasec/trivy:latest config /src --severity HIGH,CRITICAL --exit-code 1
	docker run --rm -v "$$PWD:/src" -w /src semgrep/semgrep:latest semgrep scan --config p/java --config p/typescript --config p/owasp-top-ten --error --metrics=off

contracts: ## Vérifie les contrats JSON (schémas, exemples, contre-exemples)
	npm run contracts

locked-tests: ## Vérifie qu'aucun test verrouillé ni contrat n'a changé (make locked-tests LOCK=<sha>)
	@bash scripts/check-locked-tests.sh "$(LOCK)"

branch: ## Vérifie le nom de la branche courante
	@bash scripts/check-branch-name.sh "$$(git rev-parse --abbrev-ref HEAD)"

qa-fast: branch secrets contracts lint test ## Contrôles rapides avant un push (~1-2 min)

qa: branch secrets contracts lint it security ## Tous les contrôles du workflow qa, en local

## --- Plateforme -----------------------------------------------------------
jars: ## Construit les jars copiés dans les images Docker
	$(MVN) package -DskipTests

up: jars ## Démarre la plateforme (PROFILE=core par défaut)
	$(COMPOSE) --profile $(PROFILE) up -d --build

up-all: jars ## Démarre tout : core + observability + ai
	$(COMPOSE) --profile core --profile observability --profile ai up -d --build

down: ## Arrête la plateforme
	$(COMPOSE) --profile core --profile observability --profile ai down

logs: ## Suit les logs (ex. make logs S=appointment-service)
	$(COMPOSE) logs -f $(S)

ps: ## État des conteneurs
	$(COMPOSE) ps

demo-data: ## Crée les données de démo (plateforme démarrée, rejouable)
	@bash infrastructure/demo/demo-data.sh

clean: ## Supprime les builds locaux
	$(MVN) clean
	rm -rf $(FRONT)/dist

## --- Responsable des fusions ----------------------------------------------
protect-main: ## Crée les règles de protection de main (ex. make protect-main REPO=owner/repo)
	@test -n "$(REPO)" || (echo "Précisez REPO=owner/repo" && exit 1)
	bash scripts/protect-main.sh $(REPO)
