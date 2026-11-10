import os
import sys
import requests
from openai import OpenAI

def main():
    api_key = os.environ.get('EVRONA_API_KEY')
    base_url = os.environ.get('EVRONA_BASE_URL')
    model_name = os.environ.get('TARGET_MODEL')
    pr_num = os.environ.get('PR_NUMBER')
    repo = os.environ.get('REPO')
    token = os.environ.get('GITHUB_TOKEN')

    if not api_key:
        print('Ошибка: Секрет EVRONA_API_KEY не найден в настройках репозитория.')
        sys.exit(1)

    client = OpenAI(api_key=api_key, base_url=base_url)

    headers = {'Authorization': f'Bearer {token}'}
    pr_url = f'https://github.com{repo}/pulls/{pr_num}'
    
    diff_response = requests.get(pr_url, headers={**headers, 'Accept': 'application.vnd.github.v3.diff'})
    code_diff = diff_response.text

    if not code_diff.strip():
        print('Изменений в коде не обнаружено.')
        sys.exit(0)

    if len(code_diff) > 20000:
        code_diff = code_diff[:20000] + '\n\n... [Код обрезан, так как он слишком длинный для анализа] ...'

    try:
        response = client.chat.completions.create(
            model=model_name,
            messages=[
                {'role': 'system', 'content': 'Ты опытный ревьюер кода. Проанализируй этот git diff, найди баги, критические уязвимости или места для оптимизации. Отвечай кратко и емко на русском языке.'},
                {'role': 'user', 'content': f'Вот изменения в коде:\n\n{code_diff}'}
            ],
            temperature=0.3
        )
        review_comment = response.choices.message.content
    except Exception as e:
        print(f'Ошибка при запросе к Evrona API: {e}')
        sys.exit(1)

    comment_url = f'https://github.com{repo}/issues/{pr_num}/comments'
    res = requests.post(comment_url, headers=headers, json={'body': f'### 🤖 Ревью от ИИ-агента (Модель: {model_name})\n\n{review_comment}'})
    
    if res.status_code == 201:
        print('Комментарий успешно добавлен в Pull Request!')
    else:
        print(f'Не удалось оставить комментарий. Код ответа GitHub: {res.status_code}, Текст: {res.text}')

if __name__ == '__main__':
    main()
