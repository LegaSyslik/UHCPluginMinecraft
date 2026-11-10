import os
import sys
import requests

def main():
    api_key = os.environ.get('EVRONA_API_KEY')
    base_url = os.environ.get('EVRONA_BASE_URL')
    model_name = os.environ.get('TARGET_MODEL')
    pr_num = os.environ.get('PR_NUMBER')
    repo = os.environ.get('REPO')
    github_token = os.environ.get('GITHUB_TOKEN')

    if not api_key:
        print('Ошибка: Секрет EVRONA_API_KEY не найден.')
        sys.exit(1)

    gh_headers = {'Authorization': f'Bearer {github_token}'}
    pr_url = f'https://github.com{repo}/pulls/{pr_num}'
    
    diff_response = requests.get(pr_url, headers={**gh_headers, 'Accept': 'application.vnd.github.v3.diff'})
    code_diff = diff_response.text

    if not code_diff.strip():
        print('Изменений в коде не обнаружено.')
        sys.exit(0)

    if len(code_diff) > 20000:
        code_diff = code_diff[:20000] + '\n\n... [Код обрезан из-за лимита длины] ...'

    # Формируем прямой JSON-запрос к Evrona в обход OpenAI SDK
    evrona_headers = {
        'Authorization': f'Bearer {api_key}',
        'Content-Type': 'application/json'
    }
    
    payload = {
        'model': model_name,
        'messages': [
            {'role': 'system', 'content': 'Ты опытный ревьюер кода. Проанализируй этот git diff, найди баги, критические уязвимости или места для оптимизации. Отвечай кратко на русском языке.'},
            {'role': 'user', 'content': f'Вот изменения в коде:\n\n{code_diff}'}
        ],
        'temperature': 0.3
    }

    try:
        # Отправляем запрос строго на указанный вами URL
        response = requests.post(base_url, headers=evrona_headers, json=payload)
        
        if response.status_code != 200:
            print(f'Ошибка Evrona API. Код: {response.status_code}, Текст: {response.text}')
            sys.exit(1)
            
        result_json = response.json()
        review_comment = result_json['choices'][0]['message']['content']
    except Exception as e:
        print(f'Не удалось обработать запрос к Evrona: {e}')
        sys.exit(1)

    comment_url = f'https://github.com{repo}/issues/{pr_num}/comments'
    res = requests.post(comment_url, headers=gh_headers, json={'body': f'### 🤖 Ревью от ИИ-агента (Модель: {model_name})\n\n{review_comment}'})
    
    if res.status_code == 201:
        print('Комментарий успешно добавлен в Pull Request!')
    else:
        print(f'Не удалось оставить комментарий в GitHub. Код: {res.status_code}')

if __name__ == '__main__':
    main()
