---
name: github
description: Работа с GitHub — issues, PR. Используй, когда просят «покажи issues», «создай issue», «что с PR #...».
---

# GitHub

## Когда использовать
- «Какие открытые issues в owner/repo?»
- «Создай issue "..." в owner/repo»
- «Что с пулл-реквестом #42?»

## Как использовать
- Список: `github_list_issues(repo="owner/name", state="open")`
- Создать: `github_create_issue(repo="owner/name", title="...", body="...")`
- PR: `github_pr_status(repo="owner/name", number=42)`

## Ограничения
- Только репозитории, к которым у токена есть доступ.
- Создание issue — side effect, только по явной просьбе пользователя.
- Если GitHub API недоступен (сеть, 401) — сообщи об ошибке, не выдумывай данные.